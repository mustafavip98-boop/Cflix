package com.ciflix.app.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.MediaItem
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
    libraryRepository: LibraryRepository
) : ViewModel() {

    private val sectionsFlow = MutableStateFlow<List<HomeCatalogSection>>(emptyList())
    private val loadingFlow = MutableStateFlow(true)
    private val refreshingFlow = MutableStateFlow(false)
    private val activeCountFlow = MutableStateFlow(0)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val quickFilterFlow = MutableStateFlow(HomeQuickFilter.ALL)
    private val selectedGenreFlow = MutableStateFlow<String?>(null)

    private val organizedFlow = combine(
        sectionsFlow,
        libraryRepository.observeHistory(),
        libraryRepository.observeFavorites(),
        quickFilterFlow,
        selectedGenreFlow
    ) { sections, history, favorites, quickFilter, genre ->
        HomeCatalogOrganizer.organize(
            rawSections = sections,
            history = history,
            favorites = favorites,
            quickFilter = quickFilter,
            selectedGenre = genre
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<HomeUiState> = combine(
        combine(loadingFlow, refreshingFlow, activeCountFlow, errorFlow) { loading, refreshing, count, err ->
            Triple(loading to refreshing, count, err)
        },
        organizedFlow,
        quickFilterFlow,
        selectedGenreFlow
    ) { status, organized, quickFilter, genre ->
        HomeUiState(
            isLoading = status.first.first,
            isRefreshing = status.first.second,
            heroItems = organized.heroItems,
            continueWatching = organized.continueWatching,
            continueEpisodes = organized.continueEpisodes,
            watchedMediaIds = organized.watchedMediaIds,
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
                    sectionsFlow.value = res.sections
                    activeCountFlow.value = res.activeSourceCount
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

    fun compositeKey(item: MediaItem): String = unifiedMediaEngine.compositeKey(item)
}
