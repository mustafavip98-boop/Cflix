package com.ciflix.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.engine.UnifiedMediaEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val selectedType: MediaType? = null,
    val isSearching: Boolean = false,
    val results: List<MediaItem> = emptyList(),
    val hasSearched: Boolean = false,
    val error: String? = null
) {
    val filteredResults: List<MediaItem>
        get() = if (selectedType == null) results else results.filter { it.type == selectedType }
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val unifiedMediaEngine: UnifiedMediaEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    fun onQueryChange(q: String) {
        _uiState.update { it.copy(query = q) }
    }

    fun onFilterType(type: MediaType?) {
        _uiState.update { it.copy(selectedType = type) }
    }

    fun executeSearch() {
        val q = _uiState.value.query.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, error = null, hasSearched = true) }
            runCatching { unifiedMediaEngine.search(q) }
                .onSuccess { items ->
                    _uiState.update { it.copy(isSearching = false, results = items) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSearching = false, error = err.message ?: "فشل البحث") }
                }
        }
    }

    fun compositeKey(item: MediaItem): String = unifiedMediaEngine.compositeKey(item)
}
