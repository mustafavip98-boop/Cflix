package com.ciflix.app.ui.section

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.domain.util.SectionTitleSanitizer
import com.ciflix.app.engine.SectionFeedSnapshot
import com.ciflix.app.engine.UnifiedMediaEngine
import com.ciflix.app.ui.navigation.CifliXRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SectionAllUiState(
    val sectionId: String = "",
    val title: String = "",
    val pluginName: String = "",
    val items: List<MediaItem> = emptyList(),
    val filteredItems: List<MediaItem> = emptyList(),
    val selectedTypeFilter: MediaType? = null,
    val availableTypes: List<MediaType> = emptyList(),
    val canLoadMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isInitialLoading: Boolean = false,
    val errorMessage: String? = null,
    val watchedMediaIds: Set<String> = emptySet(),
    val progressByMediaId: Map<String, Float> = emptyMap()
)

@HiltViewModel
class SectionAllViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val unifiedMediaEngine: UnifiedMediaEngine,
    libraryRepository: LibraryRepository
) : ViewModel() {

    private val route = savedStateHandle.toRoute<CifliXRoute.SectionAll>()
    private val sectionId: String = route.sectionId

    private val feedFlow = MutableStateFlow<SectionFeedSnapshot?>(unifiedMediaEngine.getSectionFeed(sectionId))
    private val typeFilterFlow = MutableStateFlow<MediaType?>(null)
    private val loadingMoreFlow = MutableStateFlow(false)
    private val initialLoadingFlow = MutableStateFlow(feedFlow.value == null)
    private val errorFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SectionAllUiState> = combine(
        feedFlow,
        typeFilterFlow,
        loadingMoreFlow,
        initialLoadingFlow,
        combine(errorFlow, libraryRepository.observeHistory()) { err, history -> err to history }
    ) { feed, typeFilter, isLoadingMore, isInitialLoading, errAndHistory ->
        val (err, history) = errAndHistory
        val allItems = feed?.items.orEmpty()
        val availableTypes = allItems.map { it.type }.distinct()
        val filtered = if (typeFilter == null) {
            allItems
        } else {
            allItems.filter { it.type == typeFilter }
        }

        val watchedIds = hashSetOf<String>()
        val progressMap = hashMapOf<String, Float>()
        history.forEach { entry ->
            val frac = if (entry.durationMs > 0L) {
                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val prev = progressMap[entry.mediaId]
            if (prev == null || frac > prev) progressMap[entry.mediaId] = frac
            if (frac >= 0.90f) watchedIds.add(entry.mediaId)
        }

        val resolvedPluginName = feed?.pluginName.orEmpty()
        val cleanTitle = SectionTitleSanitizer.cleanSectionTitle(
            rawTitle = feed?.title?.ifBlank { route.title } ?: route.title,
            pluginName = resolvedPluginName,
            extraAliases = listOfNotNull(feed?.sourceSection?.pluginId)
        )

        SectionAllUiState(
            sectionId = sectionId,
            title = cleanTitle,
            pluginName = resolvedPluginName,
            items = allItems,
            filteredItems = filtered,
            selectedTypeFilter = typeFilter,
            availableTypes = availableTypes,
            canLoadMore = feed?.canLoadMore == true,
            isLoadingMore = isLoadingMore,
            isInitialLoading = isInitialLoading,
            errorMessage = err,
            watchedMediaIds = watchedIds,
            progressByMediaId = progressMap
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SectionAllUiState(
            sectionId = sectionId,
            title = SectionTitleSanitizer.cleanSectionTitle(
                rawTitle = route.title,
                pluginName = feedFlow.value?.pluginName.orEmpty()
            )
        )
    )

    init {
        if (feedFlow.value == null) {
            reloadIfMissing()
        }
    }

    private fun reloadIfMissing() {
        viewModelScope.launch {
            initialLoadingFlow.value = true
            runCatching {
                unifiedMediaEngine.loadHome(forceRefresh = false)
                unifiedMediaEngine.getSectionFeed(sectionId)
            }.onSuccess { snap ->
                feedFlow.value = snap
            }.onFailure { err ->
                errorFlow.value = err.message ?: "تعذر تحميل القسم."
            }
            initialLoadingFlow.value = false
        }
    }

    fun selectTypeFilter(type: MediaType?) {
        typeFilterFlow.value = if (typeFilterFlow.value == type) null else type
    }

    fun loadMore() {
        val cur = feedFlow.value ?: return
        if (!cur.canLoadMore || loadingMoreFlow.value) return
        viewModelScope.launch {
            loadingMoreFlow.value = true
            errorFlow.value = null
            runCatching {
                unifiedMediaEngine.loadMoreSectionItems(sectionId)
            }.onSuccess { updated ->
                if (updated != null) {
                    feedFlow.value = updated
                }
            }.onFailure { err ->
                errorFlow.value = err.message
            }
            loadingMoreFlow.value = false
        }
    }

    fun compositeKey(item: MediaItem): String = unifiedMediaEngine.compositeKey(item)
}
