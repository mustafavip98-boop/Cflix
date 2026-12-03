package com.ciflix.app.data.repository

import com.ciflix.app.cloudstream.CloudStreamRepoClient
import com.ciflix.app.cloudstream.Cs3PluginLoader
import com.ciflix.app.cloudstream.CsCompatibilityStatus
import com.ciflix.app.cloudstream.CsInstallState
import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.cloudstream.CsRemotePluginEntry
import com.ciflix.app.cloudstream.CsRepositoryRecord
import com.ciflix.app.data.local.CifliXDao
import com.ciflix.app.data.local.CsPluginEntity
import com.ciflix.app.data.local.CsRepositoryEntity
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.ciflix.app.domain.util.MediaDomainUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudStreamRepositoryImpl @Inject constructor(
    private val dao: CifliXDao,
    private val repoClient: CloudStreamRepoClient,
    private val pluginLoader: Cs3PluginLoader,
    private val json: Json
) : CloudStreamRepository {

    private val loadMutex = Mutex()

    override fun observeRepositories(): Flow<List<CsRepositoryRecord>> =
        dao.observeCsRepositories().map { list -> list.map { it.toDomain() } }

    override fun observePlugins(): Flow<List<CsPluginRecord>> =
        dao.observeCsPlugins().map { list -> list.map { it.toDomain() } }

    override suspend fun addOrRefreshRepository(repoUrl: String): Result<CsRepositoryRecord> = runCatching {
        val fetched = repoClient.fetchRepository(repoUrl)
        val cleanUrl = repoUrl.trim()
        val repoId = "cs_repo_" + cleanUrl.hashCode().toUInt().toString(16)
        val now = System.currentTimeMillis()

        val repoEntity = CsRepositoryEntity(
            id = repoId,
            name = fetched.manifest.name,
            description = fetched.manifest.description,
            iconUrl = fetched.manifest.iconUrl,
            repoUrl = cleanUrl,
            manifestVersion = fetched.manifest.manifestVersion,
            pluginListsJson = json.encodeToString(fetched.resolvedPluginLists),
            updatedAtEpochMs = now
        )
        dao.upsertCsRepository(repoEntity)

        for (remote in fetched.plugins) {
            val key = "${repoId}::${remote.internalName}"
            val existing = dao.getCsPlugin(key)
            val initialCompat = if (remote.apiVersion == 1) {
                CsCompatibilityStatus.COMPATIBLE
            } else {
                CsCompatibilityStatus.INCOMPATIBLE_API_VERSION
            }
            val updated = CsPluginEntity(
                pluginKey = key,
                repoId = repoId,
                internalName = remote.internalName,
                name = remote.name,
                description = remote.description ?: remote.tvTypes.joinToString(" • "),
                version = remote.version,
                installedVersion = existing?.installedVersion,
                apiVersion = remote.apiVersion,
                language = remote.language ?: "ar",
                tvTypesJson = json.encodeToString(remote.tvTypes),
                iconUrl = remote.iconUrl,
                downloadUrl = remote.url,
                authorsJson = json.encodeToString(remote.authors),
                fileSize = remote.fileSize,
                remoteStatus = remote.status,
                installState = existing?.installState ?: if (initialCompat == CsCompatibilityStatus.COMPATIBLE) {
                    CsInstallState.NOT_INSTALLED.name
                } else {
                    CsInstallState.INCOMPATIBLE.name
                },
                compatibilityStatus = existing?.compatibilityStatus ?: initialCompat.name,
                enabled = existing?.enabled ?: false,
                userConsentAccepted = existing?.userConsentAccepted ?: false,
                archiveSha256 = existing?.archiveSha256,
                dexPath = existing?.dexPath,
                pluginClassName = existing?.pluginClassName,
                flaggedApisJson = existing?.flaggedApisJson ?: "[]",
                lastError = existing?.lastError ?: if (initialCompat != CsCompatibilityStatus.COMPATIBLE) {
                    "إصدار API غير مدعوم (${remote.apiVersion})"
                } else null,
                updatedAtEpochMs = now
            )
            dao.upsertCsPlugin(updated)
        }
        repoEntity.toDomain()
    }

    override suspend fun deleteRepository(repoId: String) {
        val plugins = dao.getCsPluginsByRepo(repoId)
        plugins.forEach { pluginLoader.deletePluginFiles(it.pluginKey) }
        dao.deleteCsPluginsByRepo(repoId)
        dao.deleteCsRepository(repoId)
    }

    override suspend fun installOrUpdatePlugin(
        pluginKey: String,
        userConsentAccepted: Boolean
    ): Result<CsPluginRecord> = runCatching {
        val existing = dao.getCsPlugin(pluginKey)
            ?: throw IllegalArgumentException("الإضافة غير موجودة.")
        if (!userConsentAccepted && !existing.userConsentAccepted) {
            throw SecurityException("يجب الموافقة الصريحة على تحذير تشغيل كود الطرف الثالث قبل التثبيت.")
        }

        dao.upsertCsPlugin(
            existing.copy(
                installState = CsInstallState.DOWNLOADING.name,
                userConsentAccepted = true,
                lastError = null,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )

        try {
            val remoteEntry = CsRemotePluginEntry(
                internalName = existing.internalName,
                name = existing.name,
                description = existing.description,
                version = existing.version,
                apiVersion = existing.apiVersion,
                language = existing.language,
                tvTypes = runCatching { json.decodeFromString<List<String>>(existing.tvTypesJson) }.getOrDefault(emptyList()),
                iconUrl = existing.iconUrl,
                url = existing.downloadUrl,
                fileSize = existing.fileSize,
                status = existing.remoteStatus,
                authors = runCatching { json.decodeFromString<List<String>>(existing.authorsJson) }.getOrDefault(emptyList())
            )

            val artifact = pluginLoader.downloadAndVerify(remoteEntry, pluginKey)
            val className = artifact.verifiedArchive.manifest.pluginClassName
                ?: throw IllegalStateException("pluginClassName مفقود.")

            pluginLoader.unloadPlugin(pluginKey)
            val runtime = pluginLoader.loadInstalledPlugin(
                pluginKey = pluginKey,
                pluginName = existing.name,
                version = existing.version,
                dexPath = artifact.dexPath,
                pluginClassName = className
            )

            if (runtime.providers.isEmpty() && runtime.extractors.isEmpty()) {
                throw IllegalStateException("تم تحميل حزمة CS3 لكنها لم تسجّل أي مزوّد MainAPI أو Extractor.")
            }

            val installedEntity = existing.copy(
                installedVersion = existing.version,
                installState = CsInstallState.INSTALLED.name,
                compatibilityStatus = CsCompatibilityStatus.COMPATIBLE.name,
                enabled = true,
                userConsentAccepted = true,
                archiveSha256 = artifact.verifiedArchive.scanResult.archiveSha256,
                dexPath = artifact.dexPath,
                pluginClassName = className,
                flaggedApisJson = json.encodeToString(artifact.verifiedArchive.scanResult.flaggedApis),
                lastError = null,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            dao.upsertCsPlugin(installedEntity)
            installedEntity.toDomain()
        } catch (t: Throwable) {
            val safeError = MediaDomainUtils.redactSensitiveData(t.message ?: t.javaClass.simpleName)
            val compat = when (t) {
                is SecurityException -> CsCompatibilityStatus.INVALID_PACKAGE
                else -> if (existing.apiVersion != 1) CsCompatibilityStatus.INCOMPATIBLE_API_VERSION else CsCompatibilityStatus.LOAD_FAILED
            }
            val failedEntity = existing.copy(
                installState = if (compat == CsCompatibilityStatus.INCOMPATIBLE_API_VERSION) {
                    CsInstallState.INCOMPATIBLE.name
                } else {
                    CsInstallState.FAILED.name
                },
                compatibilityStatus = compat.name,
                enabled = false,
                lastError = safeError,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            dao.upsertCsPlugin(failedEntity)
            throw t
        }
    }

    override suspend fun setPluginEnabled(pluginKey: String, enabled: Boolean): Result<Unit> = runCatching {
        val entity = dao.getCsPlugin(pluginKey) ?: throw IllegalArgumentException("الإضافة غير موجودة.")
        if (entity.installState != CsInstallState.INSTALLED.name) {
            throw IllegalStateException("لا يمكن تفعيل إضافة غير مثبتة بنجاح.")
        }
        if (enabled) {
            val dexPath = entity.dexPath ?: throw IllegalStateException("ملف DEX مفقود.")
            val className = entity.pluginClassName ?: throw IllegalStateException("pluginClassName مفقود.")
            pluginLoader.loadInstalledPlugin(pluginKey, entity.name, entity.version, dexPath, className)
            dao.upsertCsPlugin(entity.copy(enabled = true, lastError = null, updatedAtEpochMs = System.currentTimeMillis()))
        } else {
            pluginLoader.unloadPlugin(pluginKey)
            dao.upsertCsPlugin(entity.copy(enabled = false, updatedAtEpochMs = System.currentTimeMillis()))
        }
    }

    override suspend fun deletePlugin(pluginKey: String) {
        pluginLoader.deletePluginFiles(pluginKey)
        dao.deleteCsPlugin(pluginKey)
    }

    override suspend fun ensureEnabledPluginsLoaded() {
        loadMutex.withLock {
            val enabledList = dao.getEnabledInstalledCsPlugins()
            for (entity in enabledList) {
                if (pluginLoader.getLoadedRuntime(entity.pluginKey) != null) continue
                val dexPath = entity.dexPath ?: continue
                val className = entity.pluginClassName ?: continue
                runCatching {
                    pluginLoader.loadInstalledPlugin(
                        pluginKey = entity.pluginKey,
                        pluginName = entity.name,
                        version = entity.version,
                        dexPath = dexPath,
                        pluginClassName = className
                    )
                }.onFailure { err ->
                    dao.upsertCsPlugin(
                        entity.copy(
                            enabled = false,
                            installState = CsInstallState.FAILED.name,
                            compatibilityStatus = CsCompatibilityStatus.LOAD_FAILED.name,
                            lastError = MediaDomainUtils.redactSensitiveData(err.message ?: "فشل التشغيل"),
                            updatedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    private fun CsRepositoryEntity.toDomain(): CsRepositoryRecord = CsRepositoryRecord(
        id = id,
        name = name,
        description = description,
        iconUrl = iconUrl,
        repoUrl = repoUrl,
        manifestVersion = manifestVersion,
        pluginLists = runCatching { json.decodeFromString<List<String>>(pluginListsJson) }.getOrDefault(emptyList()),
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun CsPluginEntity.toDomain(): CsPluginRecord = CsPluginRecord(
        pluginKey = pluginKey,
        repoId = repoId,
        internalName = internalName,
        name = name,
        description = description,
        version = version,
        installedVersion = installedVersion,
        apiVersion = apiVersion,
        language = language,
        tvTypes = runCatching { json.decodeFromString<List<String>>(tvTypesJson) }.getOrDefault(emptyList()),
        iconUrl = iconUrl,
        downloadUrl = downloadUrl,
        authors = runCatching { json.decodeFromString<List<String>>(authorsJson) }.getOrDefault(emptyList()),
        fileSize = fileSize,
        remoteStatus = remoteStatus,
        installState = CsInstallState.entries.firstOrNull { it.name == installState } ?: CsInstallState.NOT_INSTALLED,
        compatibilityStatus = CsCompatibilityStatus.entries.firstOrNull { it.name == compatibilityStatus }
            ?: CsCompatibilityStatus.COMPATIBLE,
        enabled = enabled,
        userConsentAccepted = userConsentAccepted,
        archiveSha256 = archiveSha256,
        dexPath = dexPath,
        pluginClassName = pluginClassName,
        flaggedApis = runCatching { json.decodeFromString<List<String>>(flaggedApisJson) }.getOrDefault(emptyList()),
        lastError = lastError,
        updatedAtEpochMs = updatedAtEpochMs
    )
}
