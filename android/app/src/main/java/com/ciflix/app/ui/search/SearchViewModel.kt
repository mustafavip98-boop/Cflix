package com.ciflix.app.ui.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.data.local.UserPreferencesDataStore
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.engine.UnifiedMediaEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SearchUiState(
    val query: String = "",
    val selectedType: MediaType? = null,
    val isSearchingRemote: Boolean = false,
    val isInitialCatalogLoading: Boolean = false,
    val results: List<MediaItem> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val discoveryItems: List<MediaItem> = emptyList(),
    val hasSearchedRemote: Boolean = false,
    val error: String? = null,
    val watchedMediaIds: Set<String> = emptySet(),
    val progressByMediaId: Map<String, Float> = emptyMap()
) {
    val isSearching: Boolean
        get() = isSearchingRemote && results.isEmpty()

    val filteredResults: List<MediaItem>
        get() = if (selectedType == null) results else results.filter { it.type == selectedType }

    val countAll: Int get() = results.size
    val countMovies: Int get() = results.count { it.type == MediaType.MOVIE }
    val countSeries: Int get() = results.count { it.type == MediaType.SERIES }
    val countAnime: Int get() = results.count { it.type == MediaType.ANIME }
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val unifiedMediaEngine: UnifiedMediaEngine,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    libraryRepository: LibraryRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val selectedTypeFlow = MutableStateFlow<MediaType?>(null)
    private val remoteResultsFlow = MutableStateFlow<List<MediaItem>>(emptyList())
    private val isSearchingRemoteFlow = MutableStateFlow(false)
    private val isInitialCatalogLoadingFlow = MutableStateFlow(false)
    private val hasSearchedRemoteFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val catalogTickFlow = MutableStateFlow(0)

    private var debounceJob: Job? = null
    private var remoteSearchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        combine(queryFlow, selectedTypeFlow, remoteResultsFlow, isSearchingRemoteFlow) { q, type, remote, searching ->
            QuadSearchInput(q, type, remote, searching)
        },
        combine(hasSearchedRemoteFlow, errorFlow, isInitialCatalogLoadingFlow, catalogTickFlow) { hasSearched, err, initLoading, tick ->
            QuadSearchStatus(hasSearched, err, initLoading, tick)
        },
        userPreferencesDataStore.searchHistoryFlow,
        libraryRepository.observeHistory()
    ) { input, status, history, watchHistory ->
        val cachedPool = unifiedMediaEngine.getAllCachedItems()
        val trimmedQuery = input.query.trim()

        val combinedResults = if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            val localMatches = SearchQueryMatcher.filterAndRank(cachedPool, trimmedQuery)
            val normQuery = SearchQueryMatcher.normalizeForSearch(trimmedQuery)
            val merged = (localMatches + input.remoteResults)
                .distinctBy { unifiedMediaEngine.compositeKey(it) }
            val ranked = merged
                .map { item ->
                    val score = SearchQueryMatcher.scoreSearchMatch(item, normQuery)
                    item to if (score > 0) score else 50
                }
                .sortedWith(
                    compareByDescending<Pair<MediaItem, Int>> { it.second }
                        .thenByDescending { it.first.rating ?: 0.0 }
                )
                .map { it.first }
            ranked
        }

        val suggestions = SearchQueryMatcher.buildRealSuggestions(
            query = trimmedQuery,
            cachedItems = cachedPool,
            history = history,
            limit = 8
        )

        val discovery = if (trimmedQuery.isEmpty()) {
            cachedPool
                .filter { !it.posterUrl.isNullOrBlank() }
                .sortedByDescending { it.rating ?: 0.0 }
                .take(18)
        } else {
            emptyList()
        }

        val watchedIds = hashSetOf<String>()
        val progressMap = hashMapOf<String, Float>()
        watchHistory.forEach { entry ->
            val frac = if (entry.durationMs > 0L) {
                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val prev = progressMap[entry.mediaId]
            if (prev == null || frac > prev) progressMap[entry.mediaId] = frac
            if (frac >= 0.90f) watchedIds.add(entry.mediaId)
        }

        SearchUiState(
            query = input.query,
            selectedType = input.selectedType,
            isSearchingRemote = input.isSearchingRemote,
            isInitialCatalogLoading = status.isInitialCatalogLoading,
            results = combinedResults,
            recentSearches = history,
            suggestions = suggestions,
            discoveryItems = discovery,
            hasSearchedRemote = status.hasSearchedRemote,
            error = status.error,
            watchedMediaIds = watchedIds,
            progressByMediaId = progressMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchUiState()
    )

    init {
        warmupCatalogCacheIfNeeded()
    }

    private fun warmupCatalogCacheIfNeeded() {
        if (unifiedMediaEngine.getAllCachedItems().isNotEmpty()) return
        viewModelScope.launch {
            isInitialCatalogLoadingFlow.value = true
            runCatching { unifiedMediaEngine.loadHome(forceRefresh = false) }
            catalogTickFlow.value += 1
            isInitialCatalogLoadingFlow.value = false
        }
    }

    fun onQueryChange(q: String) {
        queryFlow.value = q
        errorFlow.value = null
        val trimmed = q.trim()
        debounceJob?.cancel()
        if (trimmed.isEmpty()) {
            remoteSearchJob?.cancel()
            remoteResultsFlow.value = emptyList()
            isSearchingRemoteFlow.value = false
            hasSearchedRemoteFlow.value = false
            return
        }
        if (trimmed.length >= 2) {
            debounceJob = viewModelScope.launch {
                delay(320L)
                runRemoteSearch(trimmed, persistHistory = false)
            }
        }
    }

    fun clearQuery() {
        onQueryChange("")
    }

    fun onFilterType(type: MediaType?) {
        selectedTypeFlow.value = if (selectedTypeFlow.value == type) null else type
    }

    fun executeSearch(explicitQuery: String? = null) {
        val target = (explicitQuery ?: queryFlow.value).trim()
        if (target.isEmpty()) return
        if (explicitQuery != null && queryFlow.value != target) {
            queryFlow.value = target
        }
        debounceJob?.cancel()
        viewModelScope.launch {
            userPreferencesDataStore.addSearchHistory(target)
        }
        runRemoteSearch(target, persistHistory = false)
    }

    fun selectSuggestion(suggestion: String) {
        executeSearch(suggestion)
    }

    fun removeHistoryItem(query: String) {
        viewModelScope.launch {
            userPreferencesDataStore.removeSearchHistory(query)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            userPreferencesDataStore.clearSearchHistory()
        }
    }

    private fun runRemoteSearch(trimmedQuery: String, persistHistory: Boolean) {
        remoteSearchJob?.cancel()
        remoteSearchJob = viewModelScope.launch {
            isSearchingRemoteFlow.value = true
            errorFlow.value = null
            if (persistHistory) {
                userPreferencesDataStore.addSearchHistory(trimmedQuery)
            }
            runCatching { unifiedMediaEngine.search(trimmedQuery) }
                .onSuccess { items ->
                    if (queryFlow.value.trim().equals(trimmedQuery, ignoreCase = true)) {
                        remoteResultsFlow.value = items
                        hasSearchedRemoteFlow.value = true
                        catalogTickFlow.value += 1
                    }
                }
                .onFailure { err ->
                    if (queryFlow.value.trim().equals(trimmedQuery, ignoreCase = true)) {
                        hasSearchedRemoteFlow.value = true
                        errorFlow.value = err.message ?: "تعذر إتمام البحث في بعض المصادر."
                    }
                }
            isSearchingRemoteFlow.value = false
        }
    }

    fun compositeKey(item: MediaItem): String = unifiedMediaEngine.compositeKey(item)

    private data class QuadSearchInput(
        val query: String,
        val selectedType: MediaType?,
        val remoteResults: List<MediaItem>,
        val isSearchingRemote: Boolean
    )

    private data class QuadSearchStatus(
        val hasSearchedRemote: Boolean,
        val error: String?,
        val isInitialCatalogLoading: Boolean,
        val catalogTick: Int
    )
}
