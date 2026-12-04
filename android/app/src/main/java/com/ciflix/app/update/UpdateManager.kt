package com.ciflix.app.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val platformBridge: ApkPlatformBridge
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    internal var manifestUrlOverrideForTesting: String? = null

    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val downloadClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.MINUTES)
            .build()
    }

    private var downloadJob: Job? = null
    private var lastKnownManifest: UpdateManifest? = null

    fun installedAppInfo(): InstalledAppInfo = platformBridge.getInstalledAppInfo()

    suspend fun checkForUpdates(userInitiated: Boolean = false) {
        val current = _uiState.value
        if (current is UpdateUiState.Downloading || current is UpdateUiState.Verifying) {
            return
        }

        val url = (manifestUrlOverrideForTesting ?: UpdateConfig.UPDATE_MANIFEST_URL).trim()
        if (url.isEmpty()) {
            if (userInitiated) {
                _uiState.value = UpdateUiState.NotConfigured
            }
            return
        }
        if (!UpdateLogic.isValidUpdateUrl(url)) {
            if (userInitiated) {
                _uiState.value = UpdateUiState.Error(
                    manifest = null,
                    message = "رابط ملف التحديثات (update.json) غير صالح أو لا يستخدم HTTPS.",
                    canRetry = false
                )
            }
            return
        }

        if (userInitiated) {
            _uiState.value = UpdateUiState.Checking
        }

        val installed = platformBridge.getInstalledAppInfo()

        val result = runCatching {
            withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("Cache-Control", "no-cache")
                    .build()

                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("تعذر الوصول إلى خادم التحديثات (HTTP ${response.code}).")
                    }
                    val body = response.body?.string()
                        ?: throw IOException("استجابة خادم التحديثات فارغة.")
                    UpdateLogic.parseAndValidateManifest(body, json)
                }
            }
        }

        result.onSuccess { manifest ->
            lastKnownManifest = manifest
            if (!UpdateLogic.isUpdateAvailable(installed.versionCode, manifest)) {
                cleanupStaleUpdateFiles()
                _uiState.value = if (userInitiated) {
                    UpdateUiState.UpToDate(
                        currentVersionName = installed.versionName,
                        currentVersionCode = installed.versionCode
                    )
                } else {
                    UpdateUiState.Idle
                }
                return@onSuccess
            }

            // Check if a complete, SHA-256 + signature verified APK for this exact version is already ready
            val existingApk = File(platformBridge.getUpdatesDir(), UpdateConfig.UPDATE_APK_FILE_NAME)
            val preverifiedReady = withContext(Dispatchers.IO) {
                isExistingApkValidForManifest(existingApk, manifest, installed)
            }
            if (preverifiedReady) {
                _uiState.value = UpdateUiState.ReadyToInstall(
                    manifest = manifest,
                    apkFilePath = existingApk.absolutePath,
                    apkSizeBytes = existingApk.length(),
                    permissionGranted = platformBridge.canRequestPackageInstalls()
                )
            } else {
                cleanupStaleUpdateFiles()
                _uiState.value = UpdateUiState.Available(
                    manifest = manifest,
                    currentVersionName = installed.versionName,
                    currentVersionCode = installed.versionCode
                )
            }
        }.onFailure { err ->
            if (userInitiated) {
                _uiState.value = UpdateUiState.Error(
                    manifest = null,
                    message = mapNetworkOrParseError(err),
                    canRetry = true
                )
            } else if (_uiState.value is UpdateUiState.Checking) {
                _uiState.value = UpdateUiState.Idle
            }
        }
    }

    fun startDownload() {
        val manifest = when (val s = _uiState.value) {
            is UpdateUiState.Available -> s.manifest
            is UpdateUiState.Error -> s.manifest ?: lastKnownManifest
            is UpdateUiState.ReadyToInstall -> s.manifest
            is UpdateUiState.Downloading, is UpdateUiState.Verifying -> return
            else -> lastKnownManifest
        } ?: return

        downloadJob?.cancel()
        downloadJob = scope.launch {
            executeDownloadAndVerify(manifest)
        }
    }

    internal suspend fun executeDownloadAndVerify(manifest: UpdateManifest) {
        val updatesDir = platformBridge.getUpdatesDir()
        val partFile = File(updatesDir, UpdateConfig.UPDATE_APK_PART_NAME)
        val stagingApk = File(updatesDir, UpdateConfig.UPDATE_APK_STAGING_NAME)
        val finalApk = File(updatesDir, UpdateConfig.UPDATE_APK_FILE_NAME)
        val installed = platformBridge.getInstalledAppInfo()

        _uiState.value = UpdateUiState.Downloading(
            manifest = manifest,
            bytesDownloaded = 0L,
            totalBytes = -1L,
            progressPercent = 0
        )

        try {
            if (!UpdateLogic.isValidUpdateUrl(manifest.downloadUrl)) {
                throw IllegalArgumentException("رابط تنزيل APK غير صالح.")
            }

            if (partFile.exists()) {
                partFile.delete()
            }
            if (stagingApk.exists()) {
                stagingApk.delete()
            }

            withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(manifest.downloadUrl)
                    .build()

                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("فشل تنزيل التحديث من الخادم (HTTP ${response.code}).")
                    }
                    val body = response.body ?: throw IOException("ملف التحديث غير متوفر في الاستجابة.")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    var lastEmittedPercent = -1
                    var lastEmittedAt = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                val pct = if (totalBytes > 0L) {
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                } else {
                                    0
                                }
                                if (pct != lastEmittedPercent || (now - lastEmittedAt) >= 180L) {
                                    lastEmittedPercent = pct
                                    lastEmittedAt = now
                                    _uiState.value = UpdateUiState.Downloading(
                                        manifest = manifest,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        progressPercent = pct
                                    )
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    if (downloaded <= 0L) {
                        throw IOException("تم تنزيل ملف فارغ.")
                    }
                    if (totalBytes > 0L && downloaded != totalBytes) {
                        throw IOException("انقطع الاتصال قبل اكتمال التنزيل ($downloaded / $totalBytes بايت).")
                    }
                }
            }

            _uiState.value = UpdateUiState.Verifying(manifest)

            val shaOk = withContext(Dispatchers.IO) {
                UpdateLogic.verifyFileSha256(partFile, manifest.sha256)
            }
            if (!shaOk) {
                partFile.delete()
                _uiState.value = UpdateUiState.Error(
                    manifest = manifest,
                    message = "فشل التحقق من بصمة الأمان (SHA-256). قد يكون الملف تالفاً أو معدّلاً، وتم حذفه.",
                    canRetry = true
                )
                return
            }

            val movedToStaging = partFile.renameTo(stagingApk) || runCatching {
                partFile.copyTo(stagingApk, overwrite = true)
                partFile.delete()
                true
            }.getOrDefault(false)
            if (!movedToStaging || !stagingApk.exists()) {
                partFile.delete()
                stagingApk.delete()
                throw IOException("تعذر تجهيز حزمة التحديث للفحص الأمني.")
            }

            val archiveMeta = withContext(Dispatchers.IO) {
                platformBridge.inspectDownloadedApk(stagingApk)
            }
            if (archiveMeta == null) {
                stagingApk.delete()
                _uiState.value = UpdateUiState.Error(
                    manifest = manifest,
                    message = "ملف التحديث المنزّل تالف ولا يمكن قراءته كحزمة Android صالحة.",
                    canRetry = true
                )
                return
            }

            when (val compat = UpdateLogic.verifyApkCompatibility(
                installed = installed,
                archive = archiveMeta,
                expectedVersionCode = manifest.versionCode,
                deviceSdkInt = platformBridge.getDeviceSdkInt()
            )) {
                is ApkCompatibilityResult.Incompatible -> {
                    stagingApk.delete()
                    _uiState.value = UpdateUiState.Error(
                        manifest = manifest,
                        message = compat.reasonArabic,
                        canRetry = false
                    )
                    return
                }
                ApkCompatibilityResult.Compatible -> Unit
            }

            if (finalApk.exists()) {
                finalApk.delete()
            }
            val promoted = stagingApk.renameTo(finalApk) || runCatching {
                stagingApk.copyTo(finalApk, overwrite = true)
                stagingApk.delete()
                true
            }.getOrDefault(false)

            if (!promoted || !finalApk.exists()) {
                stagingApk.delete()
                throw IOException("تعذر حفظ ملف التحديث داخل مساحة التطبيق.")
            }

            _uiState.value = UpdateUiState.ReadyToInstall(
                manifest = manifest,
                apkFilePath = finalApk.absolutePath,
                apkSizeBytes = finalApk.length(),
                permissionGranted = platformBridge.canRequestPackageInstalls()
            )
        } catch (cancel: CancellationException) {
            partFile.delete()
            stagingApk.delete()
            throw cancel
        } catch (err: Throwable) {
            partFile.delete()
            stagingApk.delete()
            _uiState.value = UpdateUiState.Error(
                manifest = manifest,
                message = mapNetworkOrParseError(err),
                canRetry = true
            )
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val manifest = lastKnownManifest
        val updatesDir = platformBridge.getUpdatesDir()
        File(updatesDir, UpdateConfig.UPDATE_APK_PART_NAME).delete()
        File(updatesDir, UpdateConfig.UPDATE_APK_STAGING_NAME).delete()
        val installed = platformBridge.getInstalledAppInfo()
        _uiState.value = if (manifest != null && UpdateLogic.isUpdateAvailable(installed.versionCode, manifest)) {
            UpdateUiState.Available(
                manifest = manifest,
                currentVersionName = installed.versionName,
                currentVersionCode = installed.versionCode
            )
        } else {
            UpdateUiState.Idle
        }
    }

    fun refreshInstallPermission() {
        val installed = platformBridge.getInstalledAppInfo()
        when (val s = _uiState.value) {
            is UpdateUiState.ReadyToInstall -> {
                if (!UpdateLogic.isUpdateAvailable(installed.versionCode, s.manifest)) {
                    cleanupStaleUpdateFiles()
                    _uiState.value = UpdateUiState.UpToDate(installed.versionName, installed.versionCode)
                } else {
                    val granted = platformBridge.canRequestPackageInstalls()
                    if (granted != s.permissionGranted) {
                        _uiState.value = s.copy(permissionGranted = granted)
                    }
                }
            }
            is UpdateUiState.InstallerLaunched -> {
                if (!UpdateLogic.isUpdateAvailable(installed.versionCode, s.manifest)) {
                    cleanupStaleUpdateFiles()
                    _uiState.value = UpdateUiState.UpToDate(installed.versionName, installed.versionCode)
                }
            }
            else -> Unit
        }
    }

    fun triggerInstallOrRequestPermission(): Boolean {
        val current = _uiState.value
        val (manifest, apkPath) = when (current) {
            is UpdateUiState.ReadyToInstall -> current.manifest to current.apkFilePath
            is UpdateUiState.InstallerLaunched -> current.manifest to current.apkFilePath
            else -> return false
        }

        val apkFile = File(apkPath)
        val installed = platformBridge.getInstalledAppInfo()
        if (!isExistingApkValidForManifest(apkFile, manifest, installed)) {
            cleanupStaleUpdateFiles()
            _uiState.value = UpdateUiState.Error(
                manifest = manifest,
                message = "انتهت صلاحية ملف التحديث أو تغيرت سلامته؛ يرجى إعادة التنزيل.",
                canRetry = true
            )
            return false
        }

        if (!platformBridge.canRequestPackageInstalls()) {
            platformBridge.launchUnknownSourcesSettings()
            _uiState.value = UpdateUiState.ReadyToInstall(
                manifest = manifest,
                apkFilePath = apkPath,
                apkSizeBytes = apkFile.length(),
                permissionGranted = false
            )
            return false
        }

        val launched = platformBridge.launchInstaller(apkFile)
        if (launched) {
            _uiState.value = UpdateUiState.InstallerLaunched(
                manifest = manifest,
                apkFilePath = apkPath
            )
            return true
        } else {
            _uiState.value = UpdateUiState.Error(
                manifest = manifest,
                message = "تعذر فتح مثبت Android الرسمي على هذا الجهاز.",
                canRetry = true
            )
            return false
        }
    }

    fun acknowledgeIdleOrUpToDate() {
        val s = _uiState.value
        if (s is UpdateUiState.UpToDate || s is UpdateUiState.NotConfigured || (s is UpdateUiState.Error && s.manifest == null)) {
            _uiState.value = UpdateUiState.Idle
        }
    }

    private fun isExistingApkValidForManifest(
        apkFile: File,
        manifest: UpdateManifest,
        installed: InstalledAppInfo
    ): Boolean {
        if (!UpdateLogic.verifyFileSha256(apkFile, manifest.sha256)) return false
        val archiveMeta = platformBridge.inspectDownloadedApk(apkFile) ?: return false
        return UpdateLogic.verifyApkCompatibility(
            installed = installed,
            archive = archiveMeta,
            expectedVersionCode = manifest.versionCode,
            deviceSdkInt = platformBridge.getDeviceSdkInt()
        ) is ApkCompatibilityResult.Compatible
    }

    private fun cleanupStaleUpdateFiles() {
        val dir = platformBridge.getUpdatesDir()
        File(dir, UpdateConfig.UPDATE_APK_PART_NAME).delete()
        File(dir, UpdateConfig.UPDATE_APK_STAGING_NAME).delete()
        File(dir, UpdateConfig.UPDATE_APK_FILE_NAME).delete()
    }

    private fun mapNetworkOrParseError(err: Throwable): String {
        val raw = err.message.orEmpty()
        return when {
            raw.contains("HTTP", ignoreCase = true) ||
                raw.contains("بصمة", ignoreCase = true) ||
                raw.contains("توقيع", ignoreCase = true) ||
                raw.contains("تنزيل", ignoreCase = true) ||
                raw.contains("انقطع", ignoreCase = true) ||
                raw.contains("تحديث", ignoreCase = true) -> raw
            err is IOException -> "تعذر الاتصال بخادم التحديثات. تحقق من اتصالك بالإنترنت وأعد المحاولة."
            else -> raw.ifBlank { "حدث خطأ غير متوقع أثناء فحص التحديث." }
        }
    }
}
