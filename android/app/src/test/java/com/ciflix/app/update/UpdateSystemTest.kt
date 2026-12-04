package com.ciflix.app.update

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateSystemTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var okHttp: OkHttpClient
    private lateinit var updatesDir: File
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val defaultCertSha =
        "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    private val otherCertSha =
        "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"

    private class FakeApkPlatformBridge(
        private val dir: File,
        var installedInfo: InstalledAppInfo,
        var archiveMetadata: ApkArchiveMetadata?,
        var installPermissionGranted: Boolean = true,
        var installerLaunchResult: Boolean = true,
        var simulatedDeviceSdk: Int = 34
    ) : ApkPlatformBridge {
        var installerLaunchedFile: File? = null
        var unknownSourcesSettingsOpenedCount = 0

        override fun getUpdatesDir(): File {
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        override fun getInstalledAppInfo(): InstalledAppInfo = installedInfo

        override fun inspectDownloadedApk(apkFile: File): ApkArchiveMetadata? =
            if (apkFile.exists() && apkFile.length() > 0L) archiveMetadata else null

        override fun canRequestPackageInstalls(): Boolean = installPermissionGranted

        override fun launchInstaller(apkFile: File): Boolean {
            installerLaunchedFile = apkFile
            return installerLaunchResult
        }

        override fun launchUnknownSourcesSettings(): Boolean {
            unknownSourcesSettingsOpenedCount += 1
            return true
        }

        override fun getDeviceSdkInt(): Int = simulatedDeviceSdk
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        okHttp = OkHttpClient()
        updatesDir = tempFolder.newFolder("ciflix_updates")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun createManager(
        bridge: FakeApkPlatformBridge,
        overrideUrl: String? = server.url("/update.json").toString()
    ): UpdateManager {
        return UpdateManager(
            okHttpClient = okHttp,
            json = json,
            platformBridge = bridge
        ).apply {
            manifestUrlOverrideForTesting = overrideUrl
        }
    }

    private fun sampleInstalled(versionCode: Int = 1, versionName: String = "1.0.0") =
        InstalledAppInfo(
            packageName = "com.ciflix.app",
            versionCode = versionCode,
            versionName = versionName,
            signingCertSha256Set = setOf(defaultCertSha)
        )

    private fun manifestJson(
        versionCode: Int,
        versionName: String,
        downloadUrl: String,
        sha256: String,
        releaseNotes: String = "تحسينات وإصلاحات جديدة",
        mandatory: Boolean = false
    ): String {
        return """
            {
              "versionCode": $versionCode,
              "versionName": "$versionName",
              "downloadUrl": "$downloadUrl",
              "releaseNotes": "$releaseNotes",
              "mandatory": $mandatory,
              "sha256": "$sha256"
            }
        """.trimIndent()
    }

    @Test
    fun unconfiguredUrlStaysIdleInBackgroundAndReportsNotConfiguredWhenManual() = runTest {
        val bridge = FakeApkPlatformBridge(updatesDir, sampleInstalled(), null)
        val manager = createManager(bridge, overrideUrl = "")

        manager.checkForUpdates(userInitiated = false)
        assertEquals(UpdateUiState.Idle, manager.uiState.value)

        manager.checkForUpdates(userInitiated = true)
        assertEquals(UpdateUiState.NotConfigured, manager.uiState.value)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun upToDateManifestHidesNotificationInBackgroundAndCleansStaleFiles() = runTest {
        val staleApk = File(updatesDir, UpdateConfig.UPDATE_APK_FILE_NAME).apply {
            writeText("old-apk-bytes")
        }
        val bridge = FakeApkPlatformBridge(updatesDir, sampleInstalled(versionCode = 2, versionName = "1.0.1"), null)
        val apkBytes = ByteArray(1024) { 1 }
        val sha = UpdateLogic.computeBytesSha256(apkBytes)
        server.enqueue(
            MockResponse().setBody(
                manifestJson(
                    versionCode = 2,
                    versionName = "1.0.1",
                    downloadUrl = server.url("/CifliX.apk").toString(),
                    sha256 = sha
                )
            )
        )

        val manager = createManager(bridge)
        manager.checkForUpdates(userInitiated = false)
        assertEquals(UpdateUiState.Idle, manager.uiState.value)
        assertFalse(staleApk.exists())

        server.enqueue(
            MockResponse().setBody(
                manifestJson(
                    versionCode = 1,
                    versionName = "1.0.0",
                    downloadUrl = server.url("/CifliX.apk").toString(),
                    sha256 = sha
                )
            )
        )
        manager.checkForUpdates(userInitiated = true)
        val state = manager.uiState.value
        assertTrue(state is UpdateUiState.UpToDate)
        assertEquals("1.0.1", (state as UpdateUiState.UpToDate).currentVersionName)
    }

    @Test
    fun newerOptionalAndMandatoryVersionsDetectedWithFullManifestMetadata() = runTest {
        val bridge = FakeApkPlatformBridge(updatesDir, sampleInstalled(versionCode = 1, versionName = "1.0.0"), null)
        val apkBytes = "fake-apk-payload".toByteArray()
        val sha = UpdateLogic.computeBytesSha256(apkBytes)

        server.enqueue(
            MockResponse().setBody(
                manifestJson(
                    versionCode = 2,
                    versionName = "1.0.1",
                    downloadUrl = server.url("/CifliX.apk").toString(),
                    sha256 = sha,
                    releaseNotes = "إصلاح مشغل الفيديو وتسريع التصفح",
                    mandatory = true
                )
            )
        )

        val manager = createManager(bridge)
        manager.checkForUpdates(userInitiated = false)

        val state = manager.uiState.value
        assertTrue(state is UpdateUiState.Available)
        val available = state as UpdateUiState.Available
        assertEquals(2, available.manifest.versionCode)
        assertEquals("1.0.1", available.manifest.versionName)
        assertTrue(available.manifest.mandatory)
        assertEquals("إصلاح مشغل الفيديو وتسريع التصفح", available.manifest.releaseNotes)
    }

    @Test
    fun serverAndMalformedJsonErrorsSilentInBackgroundButSurfaceWhenManual() = runTest {
        val bridge = FakeApkPlatformBridge(updatesDir, sampleInstalled(), null)
        server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Error"))

        val manager = createManager(bridge)
        manager.checkForUpdates(userInitiated = false)
        assertEquals(UpdateUiState.Idle, manager.uiState.value)

        server.enqueue(MockResponse().setResponseCode(503).setBody("Service Unavailable"))
        manager.checkForUpdates(userInitiated = true)
        val httpError = manager.uiState.value
        assertTrue(httpError is UpdateUiState.Error)
        assertTrue((httpError as UpdateUiState.Error).canRetry)

        server.enqueue(MockResponse().setResponseCode(200).setBody("{bad json"))
        manager.checkForUpdates(userInitiated = true)
        assertTrue(manager.uiState.value is UpdateUiState.Error)
    }

    @Test
    fun downloadSucceedsWithSha256AndSigningVerificationAndEmitsProgress() = runTest {
        val apkBytes = ByteArray(128 * 1024) { idx -> (idx % 251).toByte() }
        val sha = UpdateLogic.computeBytesSha256(apkBytes)
        val apkUrl = server.url("/CifliX-v2.apk").toString()

        server.enqueue(
            MockResponse().setBody(
                manifestJson(
                    versionCode = 2,
                    versionName = "1.0.1",
                    downloadUrl = apkUrl,
                    sha256 = sha
                )
            )
        )
        server.enqueue(MockResponse().setBody(Buffer().write(apkBytes)))

        val archiveMeta = ApkArchiveMetadata(
            packageName = "com.ciflix.app",
            versionCode = 2,
            minSdkVersion = 26,
            signingCertSha256Set = setOf(defaultCertSha)
        )
        val bridge = FakeApkPlatformBridge(
            dir = updatesDir,
            installedInfo = sampleInstalled(),
            archiveMetadata = archiveMeta,
            installPermissionGranted = true
        )

        val manager = createManager(bridge)
        val recordedStates = Collections.synchronizedList(mutableListOf<UpdateUiState>())
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            manager.uiState.toList(recordedStates)
        }

        manager.checkForUpdates(userInitiated = false)
        val available = manager.uiState.value as UpdateUiState.Available
        manager.executeDownloadAndVerify(available.manifest)

        collectJob.cancel()

        val finalState = manager.uiState.value
        assertTrue(finalState is UpdateUiState.ReadyToInstall)
        val ready = finalState as UpdateUiState.ReadyToInstall
        assertEquals(apkBytes.size.toLong(), ready.apkSizeBytes)
        assertTrue(File(ready.apkFilePath).exists())
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_PART_NAME).exists())
        assertTrue(recordedStates.any { it is UpdateUiState.Downloading })
        assertTrue(recordedStates.any { it is UpdateUiState.Verifying })
    }

    @Test
    fun downloadRejectsSha256MismatchAndDeletesCorruptedTempFile() = runTest {
        val actualBytes = ByteArray(64 * 1024) { 7 }
        val wrongSha = "a".repeat(64)
        val apkUrl = server.url("/tampered.apk").toString()

        server.enqueue(MockResponse().setBody(Buffer().write(actualBytes)))

        val archiveMeta = ApkArchiveMetadata(
            packageName = "com.ciflix.app",
            versionCode = 2,
            minSdkVersion = 26,
            signingCertSha256Set = setOf(defaultCertSha)
        )
        val bridge = FakeApkPlatformBridge(updatesDir, sampleInstalled(), archiveMeta)
        val manager = createManager(bridge)

        val manifest = UpdateManifest(
            versionCode = 2,
            versionName = "1.0.1",
            downloadUrl = apkUrl,
            releaseNotes = "تحديث أمني",
            mandatory = false,
            sha256 = wrongSha
        )
        manager.executeDownloadAndVerify(manifest)

        val state = manager.uiState.value
        assertTrue(state is UpdateUiState.Error)
        assertTrue((state as UpdateUiState.Error).canRetry)
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_PART_NAME).exists())
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_FILE_NAME).exists())
    }

    @Test
    fun interruptedDownloadOrHttp404CleansPartialFileAndEntersRetryableError() = runTest {
        val apkBytes = ByteArray(32 * 1024) { 3 }
        val sha = UpdateLogic.computeBytesSha256(apkBytes)
        server.enqueue(MockResponse().setResponseCode(404))

        val bridge = FakeApkPlatformBridge(updatesDir, sampleInstalled(), null)
        val manager = createManager(bridge)
        val manifest = UpdateManifest(
            versionCode = 2,
            versionName = "1.0.1",
            downloadUrl = server.url("/missing.apk").toString(),
            sha256 = sha
        )

        manager.executeDownloadAndVerify(manifest)

        val state = manager.uiState.value
        assertTrue(state is UpdateUiState.Error)
        assertTrue((state as UpdateUiState.Error).canRetry)
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_PART_NAME).exists())
    }

    @Test
    fun signingCertificateAndPackageCompatibilityProtectsUserDataOnUpgrade() = runTest {
        val apkBytes = ByteArray(16 * 1024) { 9 }
        val sha = UpdateLogic.computeBytesSha256(apkBytes)
        val manifest = UpdateManifest(
            versionCode = 2,
            versionName = "1.0.1",
            downloadUrl = server.url("/cert-mismatch.apk").toString(),
            sha256 = sha
        )

        // Case A: mismatched signing key must be rejected to preserve Room and DataStore user data
        server.enqueue(MockResponse().setBody(Buffer().write(apkBytes)))
        val wrongSigBridge = FakeApkPlatformBridge(
            dir = updatesDir,
            installedInfo = sampleInstalled(),
            archiveMetadata = ApkArchiveMetadata(
                packageName = "com.ciflix.app",
                versionCode = 2,
                minSdkVersion = 26,
                signingCertSha256Set = setOf(otherCertSha)
            )
        )
        val wrongSigManager = createManager(wrongSigBridge)
        wrongSigManager.executeDownloadAndVerify(manifest)
        val sigErr = wrongSigManager.uiState.value
        assertTrue(sigErr is UpdateUiState.Error)
        assertFalse((sigErr as UpdateUiState.Error).canRetry)
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_FILE_NAME).exists())

        // Case B: mismatched packageId must also be rejected
        val pkgResult = UpdateLogic.verifyApkCompatibility(
            installed = sampleInstalled(),
            archive = ApkArchiveMetadata(
                packageName = "com.other.app",
                versionCode = 2,
                minSdkVersion = 26,
                signingCertSha256Set = setOf(defaultCertSha)
            ),
            expectedVersionCode = 2,
            deviceSdkInt = 34
        )
        assertTrue(pkgResult is ApkCompatibilityResult.Incompatible)

        // Case C: minSdk higher than device API must be rejected
        val sdkResult = UpdateLogic.verifyApkCompatibility(
            installed = sampleInstalled(),
            archive = ApkArchiveMetadata(
                packageName = "com.ciflix.app",
                versionCode = 2,
                minSdkVersion = 36,
                signingCertSha256Set = setOf(defaultCertSha)
            ),
            expectedVersionCode = 2,
            deviceSdkInt = 34
        )
        assertTrue(sdkResult is ApkCompatibilityResult.Incompatible)
    }

    @Test
    fun installerLaunchRequiresPermissionAndNeverClaimsCompletionEarly() = runTest {
        val apkBytes = ByteArray(24 * 1024) { 5 }
        val sha = UpdateLogic.computeBytesSha256(apkBytes)
        server.enqueue(MockResponse().setBody(Buffer().write(apkBytes)))

        val archiveMeta = ApkArchiveMetadata(
            packageName = "com.ciflix.app",
            versionCode = 2,
            minSdkVersion = 26,
            signingCertSha256Set = setOf(defaultCertSha)
        )
        val bridge = FakeApkPlatformBridge(
            dir = updatesDir,
            installedInfo = sampleInstalled(),
            archiveMetadata = archiveMeta,
            installPermissionGranted = false
        )
        val manager = createManager(bridge)
        val manifest = UpdateManifest(
            versionCode = 2,
            versionName = "1.0.1",
            downloadUrl = server.url("/CifliX.apk").toString(),
            sha256 = sha
        )

        manager.executeDownloadAndVerify(manifest)
        val readyBeforePerm = manager.uiState.value as UpdateUiState.ReadyToInstall
        assertFalse(readyBeforePerm.permissionGranted)

        // Attempting install without permission routes to system unknown-sources settings first
        val launchedWithoutPerm = manager.triggerInstallOrRequestPermission()
        assertFalse(launchedWithoutPerm)
        assertEquals(1, bridge.unknownSourcesSettingsOpenedCount)
        assertNull(bridge.installerLaunchedFile)

        // User grants permission and resumes app
        bridge.installPermissionGranted = true
        manager.refreshInstallPermission()
        val readyAfterPerm = manager.uiState.value as UpdateUiState.ReadyToInstall
        assertTrue(readyAfterPerm.permissionGranted)

        // Now official Android installer launches and state moves to InstallerLaunched (NOT UpToDate)
        val launchedWithPerm = manager.triggerInstallOrRequestPermission()
        assertTrue(launchedWithPerm)
        assertTrue(manager.uiState.value is UpdateUiState.InstallerLaunched)
        assertEquals(UpdateConfig.UPDATE_APK_FILE_NAME, bridge.installerLaunchedFile?.name)

        // Simulate Android actually finishing upgrade to versionCode 2
        bridge.installedInfo = sampleInstalled(versionCode = 2, versionName = "1.0.1")
        manager.refreshInstallPermission()
        assertTrue(manager.uiState.value is UpdateUiState.UpToDate)
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_FILE_NAME).exists())
    }

    @Test
    fun urlValidationAllowsHttpsAndLoopbackTestsWhileRejectingInsecureHttp() {
        assertTrue(UpdateLogic.isValidUpdateUrl("https://github.com/user/repo/releases/download/v2/update.json"))
        assertTrue(UpdateLogic.isValidUpdateUrl("http://127.0.0.1:8080/update.json"))
        assertTrue(UpdateLogic.isValidUpdateUrl("http://localhost:3000/update.json"))
        assertFalse(UpdateLogic.isValidUpdateUrl("http://example.com/CifliX.apk"))
        assertFalse(UpdateLogic.isValidUpdateUrl("ftp://example.com/CifliX.apk"))
        assertFalse(UpdateLogic.isValidUpdateUrl(""))
    }

    @Test
    fun configuredCentralUrlAndRootManifestJsonAreValid() {
        assertEquals(
            "https://raw.githubusercontent.com/mustafavip98-boop/Cflix/main/update.json",
            UpdateConfig.UPDATE_MANIFEST_URL
        )
        assertTrue(UpdateLogic.isValidUpdateUrl(UpdateConfig.UPDATE_MANIFEST_URL))

        val candidates = listOf(
            File("../../update.json"),
            File("../update.json"),
            File("update.json")
        )
        val rootManifestFile = candidates.firstOrNull { it.exists() }
            ?: error("update.json not found in repository root")

        val parsed = UpdateLogic.parseAndValidateManifest(rootManifestFile.readText(), json)
        assertTrue(parsed.versionCode >= 2)
        assertTrue(parsed.downloadUrl.startsWith("https://github.com/mustafavip98-boop/Cflix/releases/download/"))
        assertEquals(64, parsed.sha256.length)
    }

    @Test
    fun upgradeFromV101ToV102FollowsRedirectVerifiesShaAndLaunchesInstaller() = runTest {
        val apkBytes = ByteArray(96 * 1024) { idx -> (idx % 199).toByte() }
        val sha = UpdateLogic.computeBytesSha256(apkBytes)
        val releaseAssetUrl = server.url("/releases/download/v1.0.2/app-release.apk").toString()
        val cdnRedirectUrl = server.url("/cdn-assets/v1.0.2/app-release.apk").toString()

        server.enqueue(
            MockResponse().setBody(
                manifestJson(
                    versionCode = 3,
                    versionName = "1.0.2",
                    downloadUrl = releaseAssetUrl,
                    sha256 = sha,
                    releaseNotes = "تحديث CifliX v1.0.2",
                    mandatory = false
                )
            )
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", cdnRedirectUrl)
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(apkBytes))
        )

        val bridge = FakeApkPlatformBridge(
            dir = updatesDir,
            installedInfo = sampleInstalled(versionCode = 2, versionName = "1.0.1"),
            archiveMetadata = ApkArchiveMetadata(
                packageName = "com.ciflix.app",
                versionCode = 3,
                minSdkVersion = 26,
                signingCertSha256Set = setOf(defaultCertSha)
            ),
            installPermissionGranted = true
        )

        val manager = createManager(bridge)
        manager.checkForUpdates(userInitiated = false)

        val available = manager.uiState.value as UpdateUiState.Available
        assertEquals(3, available.manifest.versionCode)
        assertEquals("1.0.2", available.manifest.versionName)

        manager.executeDownloadAndVerify(available.manifest)
        val ready = manager.uiState.value as UpdateUiState.ReadyToInstall
        assertEquals(apkBytes.size.toLong(), ready.apkSizeBytes)
        assertTrue(ready.permissionGranted)

        assertTrue(manager.triggerInstallOrRequestPermission())
        assertTrue(manager.uiState.value is UpdateUiState.InstallerLaunched)
        assertEquals(UpdateConfig.UPDATE_APK_FILE_NAME, bridge.installerLaunchedFile?.name)

        bridge.installedInfo = sampleInstalled(versionCode = 3, versionName = "1.0.2")
        manager.refreshInstallPermission()
        val upToDate = manager.uiState.value as UpdateUiState.UpToDate
        assertEquals(3, upToDate.currentVersionCode)
        assertEquals("1.0.2", upToDate.currentVersionName)
        assertFalse(File(updatesDir, UpdateConfig.UPDATE_APK_FILE_NAME).exists())
    }
}
