package com.ciflix.app.data.repository

import com.ciflix.app.data.local.CifliXDao
import com.ciflix.app.data.local.PluginEntity
import com.ciflix.app.domain.model.PluginConnectionStatus
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.repository.PluginRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalPluginRepositoryImpl @Inject constructor(
    private val dao: CifliXDao
) : PluginRepository {

    override fun observePlugins(): Flow<List<PluginSource>> {
        return dao.observePlugins().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun savePlugin(plugin: PluginSource) {
        dao.upsertPlugin(plugin.toEntity())
    }

    override suspend fun setPluginEnabled(pluginId: String, enabled: Boolean) {
        dao.setPluginEnabled(pluginId, enabled)
    }

    override suspend fun deletePlugin(pluginId: String) {
        dao.deletePlugin(pluginId)
    }

    private fun PluginEntity.toDomain(): PluginSource = PluginSource(
        id = id,
        manifestId = manifestId,
        name = name,
        description = description,
        version = version,
        logoUrl = logoUrl,
        sourceUrl = url,
        baseUrl = baseUrl,
        protocol = ProtocolKind.entries.firstOrNull { it.name == protocol } ?: ProtocolKind.JSON_SOURCE,
        enabled = enabled,
        supportsCatalog = supportsCatalog,
        supportsSearch = supportsSearch,
        supportsMeta = supportsMeta,
        supportsStream = supportsStream,
        isMetadataOnly = isMetadataOnly,
        connectionStatus = PluginConnectionStatus.entries.firstOrNull { it.name == connectionStatus }
            ?: PluginConnectionStatus.ERROR,
        runtimeConstraint = runtimeConstraint,
        lastError = lastError,
        lastCheckedAtEpochMs = lastCheckedAtEpochMs
    )

    private fun PluginSource.toEntity(): PluginEntity = PluginEntity(
        id = id,
        manifestId = manifestId,
        name = name,
        description = description,
        url = sourceUrl,
        baseUrl = baseUrl,
        logoUrl = logoUrl,
        protocol = protocol.name,
        version = version,
        enabled = enabled,
        supportsCatalog = supportsCatalog,
        supportsSearch = supportsSearch,
        supportsMeta = supportsMeta,
        supportsStream = supportsStream,
        isMetadataOnly = isMetadataOnly,
        connectionStatus = connectionStatus.name,
        runtimeConstraint = runtimeConstraint,
        lastError = lastError,
        lastCheckedAtEpochMs = lastCheckedAtEpochMs
    )
}
