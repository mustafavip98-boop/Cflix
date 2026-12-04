package com.ciflix.app.update

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val releaseNotes: String = "",
    val mandatory: Boolean = false,
    val sha256: String
)

data class InstalledAppInfo(
    val packageName: String,
    val versionCode: Int,
    val versionName: String,
    val signingCertSha256Set: Set<String>
)

data class ApkArchiveMetadata(
    val packageName: String,
    val versionCode: Int,
    val minSdkVersion: Int,
    val signingCertSha256Set: Set<String>
)

sealed interface ApkCompatibilityResult {
    data object Compatible : ApkCompatibilityResult
    data class Incompatible(val reasonArabic: String) : ApkCompatibilityResult
}

@Immutable
sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object NotConfigured : UpdateUiState

    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Int
    ) : UpdateUiState

    data class Available(
        val manifest: UpdateManifest,
        val currentVersionName: String,
        val currentVersionCode: Int
    ) : UpdateUiState

    data class Downloading(
        val manifest: UpdateManifest,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progressPercent: Int
    ) : UpdateUiState

    data class Verifying(
        val manifest: UpdateManifest
    ) : UpdateUiState

    data class ReadyToInstall(
        val manifest: UpdateManifest,
        val apkFilePath: String,
        val apkSizeBytes: Long,
        val permissionGranted: Boolean
    ) : UpdateUiState

    data class InstallerLaunched(
        val manifest: UpdateManifest,
        val apkFilePath: String
    ) : UpdateUiState

    data class Error(
        val manifest: UpdateManifest? = null,
        val message: String,
        val canRetry: Boolean = true
    ) : UpdateUiState
}
