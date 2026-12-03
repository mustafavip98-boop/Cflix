package com.ciflix.app.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.WatchHistoryItem
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.domain.repository.SettingsRepository
import com.ciflix.app.player.ActivePlaybackSession
import com.ciflix.app.player.BandwidthProfile
import com.ciflix.app.player.Media3PlayerEngine
import com.ciflix.app.player.PlaybackSessionStore
import com.ciflix.app.player.SelectableTrackOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val session: ActivePlaybackSession? = null,
    val isBuffering: Boolean = false,
    val playbackError: String? = null,
    val currentTracks: Tracks = Tracks.EMPTY,
    val videoOptions: List<SelectableTrackOption> = emptyList(),
    val audioOptions: List<SelectableTrackOption> = emptyList(),
    val subtitleOptions: List<SelectableTrackOption> = emptyList()
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerEngine: Media3PlayerEngine,
    private val sessionStore: PlaybackSessionStore,
    private val libraryRepository: LibraryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState(session = sessionStore.currentSession))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    var exoPlayer: ExoPlayer? = null
        private set

    fun initPlayer(): ExoPlayer? {
        val session = sessionStore.currentSession ?: return null
        val selectedSource = session.sources.getOrNull(session.selectedSourceIndex) ?: return null

        if (exoPlayer == null) {
            val player = playerEngine.createOrGetPlayer(
                profile = BandwidthProfile.AUTO,
                customHeaders = selectedSource.headers,
                onTracksChanged = { tracks ->
                    _uiState.update {
                        it.copy(
                            currentTracks = tracks,
                            videoOptions = playerEngine.extractTrackOptions(tracks, C.TRACK_TYPE_VIDEO),
                            audioOptions = playerEngine.extractTrackOptions(tracks, C.TRACK_TYPE_AUDIO),
                            subtitleOptions = playerEngine.extractTrackOptions(tracks, C.TRACK_TYPE_TEXT)
                        )
                    }
                },
                onBufferingChanged = { buffering ->
                    _uiState.update { it.copy(isBuffering = buffering) }
                },
                onError = { message ->
                    _uiState.update { it.copy(playbackError = message, isBuffering = false) }
                }
            )
            exoPlayer = player

            viewModelScope.launch {
                val prefs = settingsRepository.preferences.first()
                val profile = when (prefs.bandwidthMode) {
                    BandwidthMode.AUTO -> BandwidthProfile.AUTO
                    BandwidthMode.LOW_360P -> BandwidthProfile.LOW_360P
                    BandwidthMode.MEDIUM_480P -> BandwidthProfile.MEDIUM_480P
                    BandwidthMode.HIGH_720P -> BandwidthProfile.HIGH_720P
                }
                playerEngine.setBandwidthProfile(profile)
            }

            playerEngine.playSource(
                source = selectedSource,
                externalSubtitles = session.externalSubtitles,
                resumePositionMs = session.resumePositionMs
            )
        }
        return exoPlayer
    }

    fun selectSource(index: Int) {
        val session = sessionStore.currentSession ?: return
        val source = session.sources.getOrNull(index) ?: return
        val currentPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        sessionStore.selectSource(index)
        _uiState.update { it.copy(session = sessionStore.currentSession, playbackError = null) }
        playerEngine.playSource(source, session.externalSubtitles, currentPos)
    }

    fun selectTrack(option: SelectableTrackOption) {
        playerEngine.selectTrack(_uiState.value.currentTracks, option)
    }

    fun toggleSubtitles(enabled: Boolean) {
        playerEngine.setSubtitleEnabled(enabled)
    }

    fun retryPlayback() {
        _uiState.update { it.copy(playbackError = null, isBuffering = true) }
        playerEngine.retryLastPlayback()
    }

    fun saveProgress(positionMs: Long, durationMs: Long) {
        val session = sessionStore.currentSession ?: return
        viewModelScope.launch {
            libraryRepository.upsertWatchProgress(
                WatchHistoryItem(
                    mediaKey = session.mediaKey,
                    mediaId = session.mediaId,
                    title = session.title,
                    posterUrl = session.posterUrl,
                    episodeId = session.episodeId,
                    season = session.season,
                    episode = session.episode,
                    episodeTitle = session.episodeTitle,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    override fun onCleared() {
        playerEngine.release()
        exoPlayer = null
        super.onCleared()
    }
}
