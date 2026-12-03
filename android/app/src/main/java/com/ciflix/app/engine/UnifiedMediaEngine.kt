package com.ciflix.app.engine

import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.repository.PluginRepository
import com.ciflix.app.domain.util.SectionTitleSanitizer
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

data class SectionFeedSnapshot(
    val id: String,
    val title: String,
    val pluginName: String,
    val items: List<MediaItem>,
    val canLoadMore: Boolean,
    val nextPage: Int = 2,
    val sourceSection: HomeCatalogSection? = null
)

@Singleton
class UnifiedMediaEngine @Inject constructor(
    private val pluginRepository: PluginRepository,
    private val nuvioAndJsonEngines: NuvioAndJsonEngines,
    private val cloudStreamEngine: CloudStreamProtocolEngine,
    private val streamResolver: StreamResolverEngine
) {
    private val itemCache = ConcurrentHashMap<String, MediaItem>()
    private val sectionFeedRegistry = ConcurrentHashMap<String, SectionFeedSnapshot>()
    private val rawSectionNextPage = ConcurrentHashMap<String, Int>()
    private val rawSectionHasNext = ConcurrentHashMap<String, Boolean>()

    @Volatile
    private var rawSectionsSnapshot: List<HomeCatalogSection> = emptyList()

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

    fun getAllCachedItems(): List<MediaItem> = itemCache.values.distinctBy(::compositeKey)

    fun invalidateHomeCache() {
        cachedHomeResult = null
        cachedHomeAtMs = 0L
    }

    private fun cacheItems(items: List<MediaItem>) {
        items.forEach { itemCache[compositeKey(it)] = it }
    }

    fun registerOrganizedSections(sectionsById: Map<String, HomeCatalogSection>) {
        sectionsById.forEach { (id, sec) ->
            cacheItems(sec.items)
            val existing = sectionFeedRegistry[id]
            val mergedItems = if (existing != null && existing.items.size > sec.items.size) {
                (sec.items + existing.items).distinctBy(::compositeKey)
            } else {
                sec.items.distinctBy(::compositeKey)
            }
            val pagerCanMore = sec.pager?.hasNext == true ||
                (id.startsWith("curated_") && rawSectionHasNext.values.any { it })
            sectionFeedRegistry[id] = SectionFeedSnapshot(
                id = id,
                title = SectionTitleSanitizer.cleanSectionTitle(
                    rawTitle = sec.title,
                    pluginName = sec.pluginName,
                    extraAliases = listOf(sec.pluginId)
                ),
                pluginName = sec.pluginName,
                items = mergedItems,
                canLoadMore = existing?.canLoadMore ?: pagerCanMore,
                nextPage = existing?.nextPage ?: 2,
                sourceSection = sec
            )
        }
    }

    fun getSectionFeed(sectionId: String): SectionFeedSnapshot? = sectionFeedRegistry[sectionId]

    suspend fun loadMoreSectionItems(sectionId: String): SectionFeedSnapshot? = supervisorScope {
        val current = sectionFeedRegistry[sectionId] ?: return@supervisorScope null
        if (!current.canLoadMore) return@supervisorScope current

        val srcSection = current.sourceSection
        val pager = srcSection?.pager
        val existingKeys = current.items.mapTo(HashSet()) { compositeKey(it) }
        val newlyFetched = mutableListOf<MediaItem>()
        var stillHasNext = false

        if (pager != null && srcSection != null) {
            val pageToFetch = current.nextPage
            val pageResult = runCatching {
                when (srcSection.protocol) {
                    ProtocolKind.CLOUDSTREAM_REPOSITORY -> {
                        cloudStreamEngine.loadSectionPage(srcSection.pluginId, pager, pageToFetch)
                    }
                    ProtocolKind.NUVIO_ADDON -> {
                        val plugins = pluginRepository.observePlugins().first()
                        val owner = plugins.firstOrNull { it.id == srcSection.pluginId }
                        val catType = pager.catalogType
                        val catId = pager.catalogId
                        if (owner != null && !catType.isNullOrBlank() && !catId.isNullOrBlank()) {
                            nuvioAndJsonEngines.fetchCatalogPage(
                                plugin = owner,
                                catalogType = catType,
                                catalogId = catId,
                                skip = current.items.size
                            )
                        } else {
                            SectionPageResult(emptyList(), hasNext = false)
                        }
                    }
                    else -> SectionPageResult(emptyList(), hasNext = false)
                }
            }.getOrDefault(SectionPageResult(emptyList(), hasNext = false))

            val uniqueAdded = pageResult.items.filter { existingKeys.add(compositeKey(it)) }
            newlyFetched.addAll(uniqueAdded)
            stillHasNext = pageResult.hasNext && uniqueAdded.isNotEmpty()
        } else if (sectionId.startsWith("curated_")) {
            val requiredType: MediaType? = when (sectionId) {
                "curated_latest_movies" -> MediaType.MOVIE
                "curated_latest_series" -> MediaType.SERIES
                "curated_anime" -> MediaType.ANIME
                else -> null
            }
            val plugins = pluginRepository.observePlugins().first()
            val pageableSections = rawSectionsSnapshot.filter { raw ->
                raw.pager != null && (rawSectionHasNext[raw.id] ?: raw.pager.hasNext)
            }
            val fetchedBatches = pageableSections.take(4).map { raw ->
                async {
                    val rawPager = raw.pager ?: return@async emptyList<MediaItem>()
                    val pageNum = rawSectionNextPage[raw.id] ?: 2
                    val res = runCatching {
                        when (raw.protocol) {
                            ProtocolKind.CLOUDSTREAM_REPOSITORY ->
                                cloudStreamEngine.loadSectionPage(raw.pluginId, rawPager, pageNum)
                            ProtocolKind.NUVIO_ADDON -> {
                                val owner = plugins.firstOrNull { it.id == raw.pluginId }
                                val ct = rawPager.catalogType
                                val cid = rawPager.catalogId
                                if (owner != null && !ct.isNullOrBlank() && !cid.isNullOrBlank()) {
                                    nuvioAndJsonEngines.fetchCatalogPage(owner, ct, cid, (pageNum - 1) * 20)
                                } else {
                                    SectionPageResult(emptyList(), hasNext = false)
                                }
                            }
                            else -> SectionPageResult(emptyList(), hasNext = false)
                        }
                    }.getOrDefault(SectionPageResult(emptyList(), hasNext = false))
                    rawSectionNextPage[raw.id] = pageNum + 1
                    rawSectionHasNext[raw.id] = res.hasNext && res.items.isNotEmpty()
                    if (res.hasNext && res.items.isNotEmpty()) stillHasNext = true
                    res.items
                }
            }.awaitAll().flatten()

            val filteredBatch = fetchedBatches.filter { item ->
                (requiredType == null || item.type == requiredType) &&
                    existingKeys.add(compositeKey(item))
            }
            newlyFetched.addAll(filteredBatch)
        }

        if (newlyFetched.isNotEmpty()) {
            cacheItems(newlyFetched)
        }

        val updated = current.copy(
            items = (current.items + newlyFetched).distinctBy(::compositeKey),
            canLoadMore = stillHasNext,
            nextPage = current.nextPage + 1
        )
        sectionFeedRegistry[sectionId] = updated
        updated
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
        allSections.forEach { sec ->
            cacheItems(sec.items)
            rawSectionNextPage[sec.id] = 2
            rawSectionHasNext[sec.id] = sec.pager?.hasNext == true
        }
        rawSectionsSnapshot = allSections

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
