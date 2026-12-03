package com.ciflix.app.ui.home

import androidx.compose.runtime.Immutable
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.LibraryBookmarkItem
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.WatchHistoryItem
import com.ciflix.app.ui.components.ContinueWatchingCardModel
import kotlin.math.roundToInt

enum class HomeQuickFilter(val label: String) {
    ALL("الكل"),
    MOVIES("أفلام"),
    SERIES("مسلسلات"),
    ANIME("أنمي")
}

@Immutable
data class HomeOrganizedCatalog(
    val heroItems: List<MediaItem> = emptyList(),
    val continueWatching: List<ContinueWatchingCardModel> = emptyList(),
    val continueEpisodes: List<ContinueWatchingCardModel> = emptyList(),
    val watchedMediaIds: Set<String> = emptySet(),
    val progressByMediaId: Map<String, Float> = emptyMap(),
    val availableGenres: List<String> = emptyList(),
    val curatedSections: List<HomeCatalogSection> = emptyList(),
    val pluginSections: List<HomeCatalogSection> = emptyList()
)

object HomeCatalogOrganizer {

    private const val COMPLETED_THRESHOLD = 0.90f
    private const val MAX_HERO_ITEMS = 5
    private const val MAX_ITEMS_PER_CURATED_ROW = 18

    fun keyOf(item: MediaItem): String = "${item.pluginId}::${item.id}"

    fun organize(
        rawSections: List<HomeCatalogSection>,
        history: List<WatchHistoryItem>,
        favorites: List<LibraryBookmarkItem>,
        quickFilter: HomeQuickFilter,
        selectedGenre: String?
    ): HomeOrganizedCatalog {
        val allUniqueItems = rawSections
            .flatMap { it.items }
            .distinctBy(::keyOf)

        val genreCounts = linkedMapOf<String, Int>()
        allUniqueItems.forEach { item ->
            item.genres.forEach { rawGenre ->
                val g = rawGenre.trim()
                if (g.isNotBlank()) {
                    genreCounts[g] = (genreCounts[g] ?: 0) + 1
                }
            }
        }
        val availableGenres = genreCounts.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)

        val filteredByType: (MediaItem) -> Boolean = { item ->
            val typeOk = when (quickFilter) {
                HomeQuickFilter.ALL -> true
                HomeQuickFilter.MOVIES -> item.type == MediaType.MOVIE
                HomeQuickFilter.SERIES -> item.type == MediaType.SERIES
                HomeQuickFilter.ANIME -> item.type == MediaType.ANIME
            }
            val genreOk = selectedGenre.isNullOrBlank() ||
                item.genres.any { it.equals(selectedGenre, ignoreCase = true) }
            typeOk && genreOk
        }

        val matchingItems = allUniqueItems.filter(filteredByType)

        // Hero items: prioritize items with backdrop/poster and rich metadata
        val heroPool = (if (matchingItems.isNotEmpty()) matchingItems else allUniqueItems)
            .filter { !it.backdropUrl.isNullOrBlank() || !it.posterUrl.isNullOrBlank() }
        val heroItems = buildDiverseHeroItems(heroPool.ifEmpty { matchingItems })

        // History classification & progress lookup
        val watchedMediaIds = hashSetOf<String>()
        val progressByMediaId = hashMapOf<String, Float>()
        val continueAll = mutableListOf<ContinueWatchingCardModel>()
        val continueEps = mutableListOf<ContinueWatchingCardModel>()

        history.forEach { entry ->
            val fraction = if (entry.durationMs > 0L) {
                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
            val completed = fraction >= COMPLETED_THRESHOLD
            val remainingMin = if (entry.durationMs > entry.positionMs) {
                ((entry.durationMs - entry.positionMs) / 60_000L).toInt()
            } else {
                0
            }
            val isEpisode = entry.episodeId != null || entry.season != null || entry.episode != null
            val epBadge = if (isEpisode) {
                val s = entry.season
                val e = entry.episode
                when {
                    s != null && e != null -> "م$s ح$e"
                    e != null -> "ح$e"
                    else -> entry.episodeTitle ?: "حلقة"
                }
            } else null

            val existingProgress = progressByMediaId[entry.mediaId]
            if (existingProgress == null || fraction > existingProgress) {
                progressByMediaId[entry.mediaId] = fraction
            }
            if (completed) {
                watchedMediaIds.add(entry.mediaId)
            }

            val card = ContinueWatchingCardModel(
                mediaKey = entry.mediaKey,
                mediaId = entry.mediaId,
                title = entry.title,
                posterUrl = entry.posterUrl,
                episodeBadge = epBadge,
                progressFraction = fraction,
                progressPercent = percent,
                remainingMinutes = remainingMin,
                isCompleted = completed
            )
            if (isEpisode && !completed && continueEps.size < 12) {
                continueEps.add(card)
            }
            if ((!completed || continueAll.size < 4) && continueAll.size < 12) {
                continueAll.add(card)
            }
        }

        // Build real curated sections from actual items (no placeholder or fake rows)
        val curated = mutableListOf<HomeCatalogSection>()
        val firstPluginId = rawSections.firstOrNull()?.pluginId ?: "ciflix_curated"
        val firstProtocol = rawSections.firstOrNull()?.protocol ?: ProtocolKind.CLOUDSTREAM_REPOSITORY

        // 1. Trending / Top Rated (sections named popular/trending/top OR rated items)
        val trendingHintItems = rawSections
            .filter { sec ->
                val t = sec.title.lowercase()
                t.contains("popular") || t.contains("trend") || t.contains("top") ||
                    t.contains("أكثر") || t.contains("مشاهدة") || t.contains("رائج") || t.contains("تقييم")
            }
            .flatMap { it.items }
            .filter(filteredByType)
            .distinctBy(::keyOf)

        val ratedItems = matchingItems
            .filter { (it.rating ?: 0.0) > 0.0 }
            .sortedByDescending { it.rating ?: 0.0 }

        val topCombined = (trendingHintItems + ratedItems)
            .distinctBy(::keyOf)
            .take(MAX_ITEMS_PER_CURATED_ROW)
        if (topCombined.size >= 2) {
            curated.add(
                HomeCatalogSection(
                    id = "curated_top_trending",
                    title = "الأكثر مشاهدة والأعلى تقييماً",
                    pluginId = firstPluginId,
                    pluginName = "مصادر متصلة",
                    protocol = firstProtocol,
                    items = topCombined
                )
            )
        }

        // 2. Latest Movies
        if (quickFilter == HomeQuickFilter.ALL || quickFilter == HomeQuickFilter.MOVIES) {
            val movieItems = matchingItems
                .filter { it.type == MediaType.MOVIE }
                .take(MAX_ITEMS_PER_CURATED_ROW)
            if (movieItems.isNotEmpty() && quickFilter == HomeQuickFilter.ALL) {
                curated.add(
                    HomeCatalogSection(
                        id = "curated_latest_movies",
                        title = "أحدث الأفلام",
                        pluginId = firstPluginId,
                        pluginName = "أفلام",
                        protocol = firstProtocol,
                        items = movieItems
                    )
                )
            }
        }

        // 3. Latest Series
        if (quickFilter == HomeQuickFilter.ALL || quickFilter == HomeQuickFilter.SERIES) {
            val seriesItems = matchingItems
                .filter { it.type == MediaType.SERIES }
                .take(MAX_ITEMS_PER_CURATED_ROW)
            if (seriesItems.isNotEmpty() && quickFilter == HomeQuickFilter.ALL) {
                curated.add(
                    HomeCatalogSection(
                        id = "curated_latest_series",
                        title = "أحدث المسلسلات",
                        pluginId = firstPluginId,
                        pluginName = "مسلسلات",
                        protocol = firstProtocol,
                        items = seriesItems
                    )
                )
            }
        }

        // 4. Anime
        if (quickFilter == HomeQuickFilter.ALL || quickFilter == HomeQuickFilter.ANIME) {
            val animeItems = matchingItems
                .filter { it.type == MediaType.ANIME }
                .take(MAX_ITEMS_PER_CURATED_ROW)
            if (animeItems.isNotEmpty() && quickFilter == HomeQuickFilter.ALL) {
                curated.add(
                    HomeCatalogSection(
                        id = "curated_anime",
                        title = "الأنمي",
                        pluginId = firstPluginId,
                        pluginName = "أنمي",
                        protocol = firstProtocol,
                        items = animeItems
                    )
                )
            }
        }

        // 5. Recommended based on user favorites/history genres or cross-catalog picks
        val affinityIds = (favorites.map { it.mediaId } + history.map { it.mediaId }).toSet()
        val preferredGenres = allUniqueItems
            .filter { keyOf(it) in affinityIds }
            .flatMap { it.genres }
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()

        val recommended = if (preferredGenres.isNotEmpty()) {
            matchingItems
                .filter { keyOf(it) !in affinityIds }
                .sortedByDescending { item ->
                    item.genres.count { it.trim().lowercase() in preferredGenres } * 10.0 + (item.rating ?: 0.0)
                }
                .take(MAX_ITEMS_PER_CURATED_ROW)
        } else {
            val heroKeys = heroItems.map(::keyOf).toSet()
            matchingItems
                .filter { keyOf(it) !in heroKeys }
                .sortedByDescending { it.year ?: 0 }
                .take(MAX_ITEMS_PER_CURATED_ROW)
        }
        if (recommended.size >= 3) {
            curated.add(
                HomeCatalogSection(
                    id = "curated_recommended",
                    title = if (preferredGenres.isNotEmpty()) "مقترح لك حسب ذوقك" else "المضاف حديثاً ومختارات",
                    pluginId = firstPluginId,
                    pluginName = "اختيارات ذكية",
                    protocol = firstProtocol,
                    items = recommended
                )
            )
        }

        // 6. Filtered per-plugin original sections
        val filteredPluginSections = rawSections.mapNotNull { section ->
            val filtered = section.items.filter(filteredByType).distinctBy(::keyOf)
            if (filtered.isEmpty()) null else section.copy(items = filtered)
        }

        return HomeOrganizedCatalog(
            heroItems = heroItems,
            continueWatching = continueAll,
            continueEpisodes = continueEps,
            watchedMediaIds = watchedMediaIds,
            progressByMediaId = progressByMediaId,
            availableGenres = availableGenres,
            curatedSections = curated,
            pluginSections = filteredPluginSections
        )
    }

    private fun buildDiverseHeroItems(candidates: List<MediaItem>): List<MediaItem> {
        if (candidates.size <= MAX_HERO_ITEMS) return candidates
        val selected = mutableListOf<MediaItem>()
        val usedKeys = hashSetOf<String>()

        // Try picking one per type/plugin first for variety
        for (type in MediaType.entries) {
            val pick = candidates.firstOrNull { it.type == type && usedKeys.add(keyOf(it)) }
            if (pick != null) selected.add(pick)
        }
        for (item in candidates) {
            if (selected.size >= MAX_HERO_ITEMS) break
            if (usedKeys.add(keyOf(item))) {
                selected.add(item)
            }
        }
        return selected
    }
}
