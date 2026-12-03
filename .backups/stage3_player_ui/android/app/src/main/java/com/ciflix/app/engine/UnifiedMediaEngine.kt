package com.ciflix.app.engine

import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.repository.PluginRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.supervisorScope
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class HomeLoadResult(
    val sections: List<HomeCatalogSection>,
    val activeSourceCount: Int
)

@Singleton
class UnifiedMediaEngine @Inject constructor(
    private val pluginRepository: PluginRepository,
    private val nuvioAndJsonEngines: NuvioAndJsonEngines,
    private val cloudStreamEngine: CloudStreamProtocolEngine,
    private val streamResolver: StreamResolverEngine
) {
    private val itemCache = ConcurrentHashMap<String, MediaItem>()

    @Volatile
    private var cachedHomeResult: HomeLoadResult? = null

    @Volatile
    private var cachedNuvioSignature: String = ""

    @Volatile
    private var cachedCsSignature: String = ""

    @Volatile
    private var cachedHomeAtMs: Long = 0L

    fun compositeKey(item: MediaItem): String = "${item.pluginId}::${item.id}"

    fun getCachedItem(compositeKey: String): MediaItem? = itemCache[compositeKey]

    fun invalidateHomeCache() {
        cachedHomeResult = null
        cachedHomeAtMs = 0L
    }

    private fun cacheItems(items: List<MediaItem>) {
        items.forEach { itemCache[compositeKey(it)] = it }
    }

    suspend fun loadHome(forceRefresh: Boolean = false): HomeLoadResult = supervisorScope {
        val nPlugins = pluginRepository.observePlugins().first().filter { it.enabled }
        val nuvioSig = nPlugins.map { "${it.id}:${it.sourceUrl}" }.sorted().joinToString("|")
        val csSigBefore = cloudStreamEngine.loadedProviderSignature()

        val existing = cachedHomeResult
        if (!forceRefresh &&
            existing != null &&
            existing.sections.isNotEmpty() &&
            cachedNuvioSignature == nuvioSig &&
            cachedCsSignature == csSigBefore &&
            (System.currentTimeMillis() - cachedHomeAtMs) < HOME_CACHE_TTL_MS
        ) {
            return@supervisorScope existing
        }

        val csDeferred = async {
            runCatching { cloudStreamEngine.fetchHomeSections() }.getOrDefault(emptyList())
        }
        val nuvioDeferred = nPlugins.map { plugin ->
            async {
                runCatching { nuvioAndJsonEngines.fetchCatalogSections(plugin) }.getOrDefault(emptyList())
            }
        }

        val csSections = csDeferred.await()
        val nuvioSections = nuvioDeferred.awaitAll().flatten()
        val allSections = csSections + nuvioSections
        allSections.forEach { cacheItems(it.items) }

        val csProviderCount = csSections
            .map { "${it.pluginId}:${it.pluginName}" }
            .distinct()
            .size

        val result = HomeLoadResult(
            sections = allSections,
            activeSourceCount = nPlugins.size + csProviderCount
        )
        cachedHomeResult = result
        cachedNuvioSignature = nuvioSig
        cachedCsSignature = cloudStreamEngine.loadedProviderSignature()
        cachedHomeAtMs = System.currentTimeMillis()
        result
    }

    suspend fun search(query: String): List<MediaItem> = supervisorScope {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@supervisorScope emptyList()
        val nPlugins = pluginRepository.observePlugins().first().filter { it.enabled }

        val csDeferred = async {
            runCatching { cloudStreamEngine.search(trimmed) }.getOrDefault(emptyList())
        }
        val nuvioDeferred = nPlugins.map { plugin ->
            async {
                runCatching { nuvioAndJsonEngines.search(plugin, trimmed) }.getOrDefault(emptyList())
            }
        }

        val combined = csDeferred.await() + nuvioDeferred.awaitAll().flatten()
        cacheItems(combined)
        combined
    }

    suspend fun loadDetail(compositeKey: String): MediaItem {
        val baseItem = itemCache[compositeKey]
            ?: throw IllegalStateException("العنصر غير متوفر في الذاكرة المؤقتة.")

        val detailed = when (baseItem.protocol) {
            ProtocolKind.CLOUDSTREAM_REPOSITORY -> {
                cloudStreamEngine.loadDetail(baseItem.pluginId, baseItem.id, baseItem.apiName)
            }
            ProtocolKind.NUVIO_ADDON, ProtocolKind.JSON_SOURCE -> {
                val plugins = pluginRepository.observePlugins().first()
                val owner = plugins.firstOrNull { it.id == baseItem.pluginId }
                if (owner != null) nuvioAndJsonEngines.loadDetail(owner, baseItem) else baseItem
            }
            ProtocolKind.NUVIO_REPOSITORY -> baseItem
        }
        itemCache[compositeKey] = detailed
        cacheItems(detailed.similarItems)
        return detailed
    }

    fun findSimilarCachedItems(target: MediaItem, limit: Int = 12): List<MediaItem> {
        val targetKey = compositeKey(target)
        val targetGenres = target.genres.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        return itemCache.values
            .asSequence()
            .filter { compositeKey(it) != targetKey }
            .distinctBy { compositeKey(it) }
            .map { candidate ->
                val sameTypeScore = if (candidate.type == target.type) 20 else 0
                val genreOverlap = candidate.genres.count { it.trim().lowercase() in targetGenres } * 10
                val samePluginBonus = if (candidate.pluginId == target.pluginId) 3 else 0
                val score = sameTypeScore + genreOverlap + samePluginBonus
                candidate to score
            }
            .filter { (candidate, score) ->
                score > 0 && (candidate.type == target.type || targetGenres.isEmpty())
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(limit)
            .toList()
    }

    suspend fun resolveStreams(compositeKey: String, episode: EpisodeItem?): ResolvedPlaybackSources {
        val item = itemCache[compositeKey]
            ?: throw IllegalStateException("تعذر العثور على بيانات العمل لاستخراج المصادر.")
        val plugins = pluginRepository.observePlugins().first()
        return streamResolver.resolvePlayableSources(item, episode, plugins)
    }

    private companion object {
        const val HOME_CACHE_TTL_MS = 3 * 60 * 1000L
    }
}
