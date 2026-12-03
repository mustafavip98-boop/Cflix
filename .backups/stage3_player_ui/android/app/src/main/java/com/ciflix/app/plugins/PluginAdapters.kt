package com.ciflix.app.plugins

sealed class SourceProtocol {
    data object NuvioAddon : SourceProtocol()
    data object NuvioRepository : SourceProtocol()
    data object CloudStreamRepository : SourceProtocol()
    data object JsonSource : SourceProtocol()
}

data class PluginCapabilities(
    val runnable: Boolean,
    val isMetadataOnly: Boolean,
    val supportsCatalog: Boolean,
    val supportsSearch: Boolean,
    val supportsMeta: Boolean,
    val supportsStream: Boolean,
    val runtimeConstraint: String? = null
)

data class ResolvedStream(
    val url: String,
    val title: String,
    val container: String,
    val headers: Map<String, String> = emptyMap(),
    val isAdaptiveBitrate: Boolean = false
)

interface SourceProtocolAdapter {
    val protocol: SourceProtocol
    suspend fun inspectManifest(rawJson: String, sourceUrl: String): PluginCapabilities
    suspend fun resolveStreams(
        mediaId: String,
        mediaType: String,
        season: Int? = null,
        episode: Int? = null
    ): List<ResolvedStream>
}

fun isCinemetaSource(rawJson: String, sourceUrl: String): Boolean {
    return rawJson.contains("cinemeta", ignoreCase = true) ||
        sourceUrl.contains("cinemeta", ignoreCase = true)
}

class CloudStreamRepositoryAdapter : SourceProtocolAdapter {
    override val protocol = SourceProtocol.CloudStreamRepository

    override suspend fun inspectManifest(rawJson: String, sourceUrl: String): PluginCapabilities {
        val hasPluginLists = rawJson.contains("\"pluginLists\"")
        val hasManifestVersion = rawJson.contains("\"manifestVersion\"")
        val isCsRepo = hasPluginLists && (hasManifestVersion || rawJson.contains("\"name\""))
        return PluginCapabilities(
            runnable = false,
            isMetadataOnly = false,
            supportsCatalog = false,
            supportsSearch = false,
            supportsMeta = false,
            supportsStream = false,
            runtimeConstraint = if (isCsRepo) {
                "مستودع CloudStream: يتم جلب قوائم plugins.json وفحص ملفات .cs3 للتأكد من توافق بيئة التنفيذ المعزولة قبل التفعيل."
            } else {
                "ملف مستودع CloudStream غير مكتمل."
            }
        )
    }

    override suspend fun resolveStreams(
        mediaId: String,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): List<ResolvedStream> = emptyList()
}

class NuvioAddonAdapter : SourceProtocolAdapter {
    override val protocol = SourceProtocol.NuvioAddon

    override suspend fun inspectManifest(rawJson: String, sourceUrl: String): PluginCapabilities {
        val cinemeta = isCinemetaSource(rawJson, sourceUrl)
        val hasStreamEndpoint = !cinemeta && (rawJson.contains("\"stream\"") || rawJson.contains("streamEndpoint"))
        val hasCatalog = rawJson.contains("\"catalog\"") || rawJson.contains("\"movies\"") || rawJson.contains("\"series\"")
        return PluginCapabilities(
            runnable = hasCatalog || hasStreamEndpoint,
            isMetadataOnly = cinemeta || (hasCatalog && !hasStreamEndpoint),
            supportsCatalog = hasCatalog,
            supportsSearch = rawJson.contains("\"search\""),
            supportsMeta = rawJson.contains("\"meta\""),
            supportsStream = hasStreamEndpoint,
            runtimeConstraint = if (!hasStreamEndpoint) {
                "إضافة بيانات وصفية فقط: لا تدرج كمصدر تشغيل."
            } else null
        )
    }

    override suspend fun resolveStreams(
        mediaId: String,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): List<ResolvedStream> = emptyList()
}

class NuvioRepositoryAdapter : SourceProtocolAdapter {
    override val protocol = SourceProtocol.NuvioRepository

    override suspend fun inspectManifest(rawJson: String, sourceUrl: String): PluginCapabilities {
        val hasPlugins = rawJson.contains("\"plugins\"") || rawJson.contains("\"addons\"")
        val hasStream = !isCinemetaSource(rawJson, sourceUrl) && rawJson.contains("\"stream\"")
        return PluginCapabilities(
            runnable = hasPlugins,
            isMetadataOnly = hasPlugins && !hasStream,
            supportsCatalog = hasPlugins,
            supportsSearch = rawJson.contains("\"search\""),
            supportsMeta = rawJson.contains("\"meta\""),
            supportsStream = hasStream
        )
    }

    override suspend fun resolveStreams(
        mediaId: String,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): List<ResolvedStream> = emptyList()
}

class JsonSourceAdapter : SourceProtocolAdapter {
    override val protocol = SourceProtocol.JsonSource

    override suspend fun inspectManifest(rawJson: String, sourceUrl: String): PluginCapabilities {
        val hasItems = rawJson.contains("\"items\"") || rawJson.contains("\"movies\"") || rawJson.contains("\"series\"")
        val hasStreams = rawJson.contains("\"streams\"") || rawJson.contains("\"streamUrl\"") || rawJson.contains("\"stream\"")
        return PluginCapabilities(
            runnable = hasItems || hasStreams,
            isMetadataOnly = hasItems && !hasStreams,
            supportsCatalog = hasItems,
            supportsSearch = hasItems,
            supportsMeta = hasItems,
            supportsStream = hasStreams,
            runtimeConstraint = if (hasItems && !hasStreams) {
                "مصدر JSON للبيانات الوصفية فقط ولا يحتوي على روابط تشغيل."
            } else null
        )
    }

    override suspend fun resolveStreams(
        mediaId: String,
        mediaType: String,
        season: Int?,
        episode: Int?
    ): List<ResolvedStream> = emptyList()
}
