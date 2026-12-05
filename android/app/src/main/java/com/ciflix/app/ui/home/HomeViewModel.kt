package com.ciflix.app.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.engine.UnifiedMediaEngine
import com.ciflix.app.ui.components.ContinueWatchingCardModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val heroItems: List<MediaItem> = emptyList(),
    val continueWatching: List<ContinueWatchingCardModel> = emptyList(),
    val continueEpisodes: List<ContinueWatchingCardModel> = emptyList(),
    val watchedMediaIds: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
    val progressByMediaId: Map<String, Float> = emptyMap(),
    val availableGenres: List<String> = emptyList(),
    val selectedQuickFilter: HomeQuickFilter = HomeQuickFilter.ALL,
    val selectedGenre: String? = null,
    val curatedSections: List<HomeCatalogSection> = emptyList(),
    val pluginSections: List<HomeCatalogSection> = emptyList(),
    val activeSourceCount: Int = 0,
    val errorMessage: String? = null
) {
    val hasAnyCatalogContent: Boolean
        get() = heroItems.isNotEmpty() || curatedSections.isNotEmpty() || pluginSections.isNotEmpty()
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val unifiedMediaEngine: UnifiedMediaEngine,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val sectionsFlow = MutableStateFlow<List<HomeCatalogSection>>(emptyList())
    private val loadingFlow = MutableStateFlow(true)
    private val refreshingFlow = MutableStateFlow(false)
    private val activeCountFlow = MutableStateFlow(0)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val quickFilterFlow = MutableStateFlow(HomeQuickFilter.ALL)
    private val selectedGenreFlow = MutableStateFlow<String?>(null)
    private val favoritesFlow = libraryRepository.observeFavorites()

    private val organizedFlow = combine(
        sectionsFlow,
        libraryRepository.observeHistory(),
        favoritesFlow,
        quickFilterFlow,
        selectedGenreFlow
    ) { sections, history, favorites, quickFilter, genre ->
        val organized = HomeCatalogOrganizer.organize(
            rawSections = sections,
            history = history,
            favorites = favorites,
            quickFilter = quickFilter,
            selectedGenre = genre
        )
        val extraSections = buildMap {
            putAll(organized.fullSectionsById)
            if (history.isNotEmpty()) {
                val cwFullItems = history.map { entry ->
                    unifiedMediaEngine.getCachedItem(entry.mediaId) ?: entry.toFallbackMediaItem()
                }.distinctBy { unifiedMediaEngine.compositeKey(it) }
                put(
                    "continue_watching",
                    HomeCatalogSection(
                        id = "continue_watching",
                        title = "متابعة المشاهدة",
                        pluginId = "ciflix_history",
                        pluginName = "السجل",
                        protocol = ProtocolKind.JSON_SOURCE,
                        items = cwFullItems,
                        totalCount = cwFullItems.size
                    )
                )

                val ceFullItems = history.filter { entry ->
                    val isEp = entry.episodeId != null || entry.season != null || entry.episode != null
                    val frac = if (entry.durationMs > 0L) entry.positionMs.toFloat() / entry.durationMs.toFloat() else 0f
                    isEp && frac < 0.90f
                }.map { entry ->
                    unifiedMediaEngine.getCachedItem(entry.mediaId) ?: entry.toFallbackMediaItem()
                }.distinctBy { unifiedMediaEngine.compositeKey(it) }
                if (ceFullItems.isNotEmpty()) {
                    put(
                        "continue_episodes",
                        HomeCatalogSection(
                            id = "continue_episodes",
                            title = "أكمل مشاهدة الحلقات",
                            pluginId = "ciflix_history",
                            pluginName = "الحلقات",
                            protocol = ProtocolKind.JSON_SOURCE,
                            items = ceFullItems,
                            totalCount = ceFullItems.size
                        )
                    )
                }
            }
        }
        unifiedMediaEngine.registerOrganizedSections(extraSections)
        organized
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<HomeUiState> = combine(
        combine(loadingFlow, refreshingFlow, activeCountFlow, errorFlow) { loading, refreshing, count, err ->
            Triple(loading to refreshing, count, err)
        },
        organizedFlow,
        favoritesFlow,
        quickFilterFlow,
        selectedGenreFlow
    ) { status, organized, favorites, quickFilter, genre ->
        HomeUiState(
            isLoading = status.first.first,
            isRefreshing = status.first.second,
            heroItems = organized.heroItems,
            continueWatching = organized.continueWatching,
            continueEpisodes = organized.continueEpisodes,
            watchedMediaIds = organized.watchedMediaIds,
            favoriteIds = favorites.mapTo(hashSetOf()) { it.mediaId },
            progressByMediaId = organized.progressByMediaId,
            availableGenres = organized.availableGenres,
            selectedQuickFilter = quickFilter,
            selectedGenre = genre,
            curatedSections = organized.curatedSections,
            pluginSections = organized.pluginSections,
            activeSourceCount = status.second,
            errorMessage = status.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) {
        viewModelScope.launch {
            if (force) {
                refreshingFlow.value = true
            } else if (sectionsFlow.value.isEmpty()) {
                loadingFlow.value = true
            }
            errorFlow.value = null
            runCatching { unifiedMediaEngine.loadHome(forceRefresh = force) }
                .onSuccess { res ->
                    if (sectionsFlow.value !== res.sections) {
                        sectionsFlow.value = res.sections
                    }
                    if (activeCountFlow.value != res.activeSourceCount) {
                        activeCountFlow.value = res.activeSourceCount
                    }
                }
                .onFailure { err ->
                    errorFlow.value = err.message ?: "تعذر تحميل المكتبة."
                }
            loadingFlow.value = false
            refreshingFlow.value = false
        }
    }

    fun selectQuickFilter(filter: HomeQuickFilter) {
        quickFilterFlow.value = filter
    }

    fun selectGenre(genre: String?) {
        selectedGenreFlow.value = if (selectedGenreFlow.value == genre) null else genre
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            libraryRepository.toggleFavorite(
                mediaId = compositeKey(item),
                title = item.title,
                posterUrl = item.posterUrl,
                type = item.type
            )
        }
    }

    fun compositeKey(item: MediaItem): String = unifiedMediaEngine.compositeKey(item)

    private fun com.ciflix.app.domain.model.WatchHistoryItem.toFallbackMediaItem(): MediaItem {
        val parts = mediaId.split("::", limit = 2)
        val pId = parts.getOrElse(0) { "ciflix_history" }
        val itemId = parts.getOrElse(1) { mediaId }
        val isSeries = episodeId != null || season != null || episode != null
        return MediaItem(
            id = itemId,
            sourceId = itemId,
            pluginId = pId,
            pluginName = "السجل",
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            type = if (isSeries) MediaType.SERIES else MediaType.MOVIE,
            title = title,
            posterUrl = posterUrl
        )
    }
}
