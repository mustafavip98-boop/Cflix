package com.ciflix.app.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.ciflix.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface ApkPlatformBridge {
    fun getUpdatesDir(): File
    fun getInstalledAppInfo(): InstalledAppInfo
    fun inspectDownloadedApk(apkFile: File): ApkArchiveMetadata?
    fun canRequestPackageInstalls(): Boolean
    fun launchInstaller(apkFile: File): Boolean
    fun launchUnknownSourcesSettings(): Boolean
    fun getDeviceSdkInt(): Int
}

@Singleton
class AndroidApkPlatformBridge @Inject constructor(
    @ApplicationContext private val context: Context
) : ApkPlatformBridge {

    override fun getUpdatesDir(): File {
        val dir = File(context.filesDir, UpdateConfig.UPDATES_DIRECTORY_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    override fun getInstalledAppInfo(): InstalledAppInfo {
        val pkgName = context.packageName
        val pkgInfo = runCatching { getPackageInfoWithSigners(pkgName) }.getOrNull()
        val versionCode = pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it).toInt() }
            ?: BuildConfig.VERSION_CODE
        val versionName = pkgInfo?.versionName?.takeIf { it.isNotBlank() }
            ?: BuildConfig.VERSION_NAME
        val signers = pkgInfo?.let(::extractSigningSha256Set).orEmpty()
        return InstalledAppInfo(
            packageName = pkgName,
            versionCode = versionCode,
            versionName = versionName,
            signingCertSha256Set = signers
        )
    }

    override fun inspectDownloadedApk(apkFile: File): ApkArchiveMetadata? {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) return null
        val pm = context.packageManager
        val flags = signingFlags()
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull() ?: return null

        archiveInfo.applicationInfo?.let { appInfo ->
            appInfo.sourceDir = apkFile.absolutePath
            appInfo.publicSourceDir = apkFile.absolutePath
        }

        val pkgName = archiveInfo.packageName ?: return null
        val vCode = PackageInfoCompat.getLongVersionCode(archiveInfo).toInt()
        val minSdk = archiveInfo.applicationInfo?.minSdkVersion ?: Build.VERSION_CODES.O
        val signers = extractSigningSha256Set(archiveInfo)

        return ApkArchiveMetadata(
            packageName = pkgName,
            versionCode = vCode,
            minSdkVersion = minSdk,
            signingCertSha256Set = signers
        )
    }

    override fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    override fun launchInstaller(apkFile: File): Boolean {
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    override fun launchUnknownSourcesSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    override fun getDeviceSdkInt(): Int = Build.VERSION.SDK_INT

    private fun getPackageInfoWithSigners(packageName: String): PackageInfo? {
        val pm = context.packageManager
        val flags = signingFlags()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        }
    }

    private fun signingFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
    }

    private fun extractSigningSha256Set(info: PackageInfo): Set<String> {
        val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val fromSigningInfo = when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
            @Suppress("DEPRECATION")
            fromSigningInfo ?: info.signatures
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return rawSignatures
            ?.mapNotNull { sig -> runCatching { UpdateLogic.computeBytesSha256(sig.toByteArray()) }.getOrNull() }
            ?.toSet()
            .orEmpty()
    }
}
