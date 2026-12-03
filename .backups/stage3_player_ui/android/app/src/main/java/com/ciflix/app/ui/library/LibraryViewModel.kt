package com.ciflix.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.domain.model.LibraryBookmarkItem
import com.ciflix.app.domain.model.WatchHistoryItem
import com.ciflix.app.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val history: List<WatchHistoryItem> = emptyList(),
    val favorites: List<LibraryBookmarkItem> = emptyList(),
    val watchLater: List<LibraryBookmarkItem> = emptyList()
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = combine(
        libraryRepository.observeHistory(),
        libraryRepository.observeFavorites(),
        libraryRepository.observeWatchLater()
    ) { history, favorites, watchLater ->
        LibraryUiState(history = history, favorites = favorites, watchLater = watchLater)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun removeHistory(mediaKey: String) {
        viewModelScope.launch {
            libraryRepository.removeHistoryEntry(mediaKey)
        }
    }
}
