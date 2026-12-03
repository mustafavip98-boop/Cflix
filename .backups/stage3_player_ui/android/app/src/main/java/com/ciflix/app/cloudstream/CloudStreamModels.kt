package com.ciflix.app.cloudstream

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.utils.ExtractorApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CsRepoManifest(
    val name: String = "",
    val description: String = "",
    val iconUrl: String? = null,
    val manifestVersion: Int = 1,
    val pluginLists: List<String> = emptyList()
)

@Serializable
data class CsRemotePluginEntry(
    val internalName: String = "",
    val name: String = "",
    val description: String? = null,
    val version: Int = 1,
    val apiVersion: Int = 1,
    val language: String? = null,
    val tvTypes: List<String> = emptyList(),
    val iconUrl: String? = null,
    val url: String = "",
    val repositoryUrl: String? = null,
    val fileSize: Long? = null,
    val status: Int = 1,
    val authors: List<String> = emptyList()
)

@Serializable
data class Cs3PackageManifest(
    val name: String? = null,
    val pluginClassName: String? = null,
    val requiresResources: Boolean = false,
    val version: Int? = null
)

enum class CsInstallState {
    NOT_INSTALLED,
    DOWNLOADING,
    VERIFYING,
    INSTALLED,
    INCOMPATIBLE,
    FAILED
}

enum class CsCompatibilityStatus {
    COMPATIBLE,
    INCOMPATIBLE_API_VERSION,
    REQUIRES_RESOURCES_UNSUPPORTED,
    INVALID_PACKAGE,
    LOAD_FAILED
}

data class Cs3SecurityScanResult(
    val archiveSha256: String,
    val dexSha256: String,
    val archiveSizeBytes: Long,
    val dexSizeBytes: Long,
    val dexVersionTag: String,
    val flaggedApis: List<String>,
    val manifest: Cs3PackageManifest
)

data class CsVerifiedArchive(
    val manifest: Cs3PackageManifest,
    val dexBytes: ByteArray,
    val scanResult: Cs3SecurityScanResult,
    val compatibility: CsCompatibilityStatus,
    val incompatibilityReason: String? = null
)

data class CsLoadedPluginRuntime(
    val pluginKey: String,
    val pluginName: String,
    val version: Int,
    val pluginInstance: BasePlugin,
    val providers: List<MainAPI>,
    val extractors: List<ExtractorApi>,
    val classLoader: ClassLoader
)

data class CsRepositoryRecord(
    val id: String,
    val name: String,
    val description: String,
    val iconUrl: String?,
    val repoUrl: String,
    val manifestVersion: Int,
    val pluginLists: List<String>,
    val updatedAtEpochMs: Long
)

data class CsPluginRecord(
    val pluginKey: String,
    val repoId: String,
    val internalName: String,
    val name: String,
    val description: String,
    val version: Int,
    val installedVersion: Int?,
    val apiVersion: Int,
    val language: String,
    val tvTypes: List<String>,
    val iconUrl: String?,
    val downloadUrl: String,
    val authors: List<String>,
    val fileSize: Long?,
    val remoteStatus: Int,
    val installState: CsInstallState,
    val compatibilityStatus: CsCompatibilityStatus,
    val enabled: Boolean,
    val userConsentAccepted: Boolean,
    val archiveSha256: String?,
    val dexPath: String?,
    val pluginClassName: String?,
    val flaggedApis: List<String>,
    val lastError: String?,
    val updatedAtEpochMs: Long
) {
    val hasUpdate: Boolean
        get() = installState == CsInstallState.INSTALLED &&
            installedVersion != null &&
            version > installedVersion
}
