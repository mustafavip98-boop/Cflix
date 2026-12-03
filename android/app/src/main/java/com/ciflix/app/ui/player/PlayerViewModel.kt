package com.ciflix.app.ui.player

import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.WatchHistoryItem
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.domain.repository.SettingsRepository
import com.ciflix.app.engine.UnifiedMediaEngine
import com.ciflix.app.player.ActivePlaybackSession
import com.ciflix.app.player.BandwidthProfile
import com.ciflix.app.player.Media3PlayerEngine
import com.ciflix.app.player.PlaybackSessionStore
import com.ciflix.app.player.PlayerUiLogic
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
    val isPlaying: Boolean = true,
    val playbackError: String? = null,
    val playbackSpeed: Float = 1.0f,
    val videoQualityBadge: String? = null,
    val currentTracks: Tracks = Tracks.EMPTY,
    val videoOptions: List<SelectableTrackOption> = emptyList(),
    val audioOptions: List<SelectableTrackOption> = emptyList(),
    val subtitleOptions: List<SelectableTrackOption> = emptyList(),
    val previousEpisode: EpisodeItem? = null,
    val nextEpisode: EpisodeItem? = null,
    val autoPlayNextEnabled: Boolean = true,
    val showNextEpisodePrompt: Boolean = false,
    val isResolvingNextEpisode: Boolean = false
)

@HiltViewModel
@OptIn(UnstableApi::class)
class PlayerViewModel @Inject constructor(
    private val playerEngine: Media3PlayerEngine,
    private val sessionStore: PlaybackSessionStore,
    private val unifiedMediaEngine: UnifiedMediaEngine,
    private val libraryRepository: LibraryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        buildInitialState(sessionStore.currentSession)
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    var exoPlayer: ExoPlayer? = null
        private set

    private fun buildInitialState(session: ActivePlaybackSession?): PlayerUiState {
        val adj = PlayerUiLogic.findAdjacentEpisodes(
            episodesQueue = session?.episodesQueue.orEmpty(),
            currentEpisodeId = session?.episodeId
        )
        return PlayerUiState(
            session = session,
            previousEpisode = adj.previous,
            nextEpisode = adj.next
        )
    }

    fun initPlayer(): ExoPlayer? {
        val session = sessionStore.currentSession ?: return null
        val selectedSource = session.sources.getOrNull(session.selectedSourceIndex) ?: return null

        if (exoPlayer == null) {
            val player = playerEngine.createOrGetPlayer(
                profile = BandwidthProfile.AUTO,
                preferredSubtitleLang = "ar",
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
                onIsPlayingChanged = { playing ->
                    _uiState.update { it.copy(isPlaying = playing) }
                },
                onVideoFormatChanged = { format ->
                    _uiState.update {
                        it.copy(videoQualityBadge = PlayerUiLogic.formatVideoQualityBadge(format))
                    }
                },
                onPlaybackEnded = {
                    val state = _uiState.value
                    if (state.nextEpisode != null && !state.isResolvingNextEpisode) {
                        _uiState.update { it.copy(showNextEpisodePrompt = true, isBuffering = false) }
                    }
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
                playerEngine.setPreferredSubtitleLanguage(prefs.preferredSubtitleLang)
                _uiState.update { it.copy(autoPlayNextEnabled = prefs.autoPlayNextEpisode) }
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
        _uiState.update {
            it.copy(
                session = sessionStore.currentSession,
                playbackError = null,
                isBuffering = true
            )
        }
        playerEngine.playSource(source, session.externalSubtitles, currentPos)
        playerEngine.setPlaybackSpeed(_uiState.value.playbackSpeed)
    }

    fun selectTrack(option: SelectableTrackOption) {
        playerEngine.selectTrack(_uiState.value.currentTracks, option)
    }

    fun clearVideoQualityOverride() {
        playerEngine.clearVideoQualityOverride()
    }

    fun toggleSubtitles(enabled: Boolean) {
        playerEngine.setSubtitleEnabled(enabled)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        playerEngine.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun dismissNextEpisodePrompt() {
        _uiState.update { it.copy(showNextEpisodePrompt = false) }
    }

    fun playNextEpisode() {
        val next = _uiState.value.nextEpisode ?: return
        playEpisode(next)
    }

    fun playPreviousEpisode() {
        val prev = _uiState.value.previousEpisode ?: return
        playEpisode(prev)
    }

    fun playEpisode(targetEpisode: EpisodeItem) {
        val session = sessionStore.currentSession ?: return
        if (_uiState.value.isResolvingNextEpisode) return

        val curPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val curDur = exoPlayer?.duration?.coerceAtLeast(1L) ?: 1L
        if (curPos > 2_000L) {
            saveProgress(curPos, curDur)
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResolvingNextEpisode = true,
                    showNextEpisodePrompt = false,
                    playbackError = null,
                    isBuffering = true
                )
            }
            runCatching {
                unifiedMediaEngine.resolveStreams(session.mediaId, targetEpisode)
            }.onSuccess { resolved ->
                if (resolved.streams.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isResolvingNextEpisode = false,
                            isBuffering = false,
                            playbackError = resolved.failureReason ?: "تعذر العثور على مصادر للحلقة المختارة."
                        )
                    }
                    return@onSuccess
                }

                val newMediaKey = "${session.mediaId}::${targetEpisode.id}"
                val savedEntry = runCatching {
                    libraryRepository.observeHistory().first()
                        .firstOrNull { it.mediaKey == newMediaKey }
                }.getOrNull()
                val resumeMs = if (savedEntry != null && savedEntry.durationMs > 0L) {
                    val frac = savedEntry.positionMs.toFloat() / savedEntry.durationMs.toFloat()
                    if (frac in 0.02f..0.90f) savedEntry.positionMs else 0L
                } else {
                    0L
                }

                val updatedTitle = "${session.baseTitle} - ${targetEpisode.title}"
                sessionStore.updateSession { cur ->
                    cur.copy(
                        mediaKey = newMediaKey,
                        title = updatedTitle,
                        episodeId = targetEpisode.id,
                        season = targetEpisode.season,
                        episode = targetEpisode.episode,
                        episodeTitle = targetEpisode.title,
                        sources = resolved.streams,
                        selectedSourceIndex = 0,
                        externalSubtitles = resolved.subtitles,
                        resumePositionMs = resumeMs
                    )
                }

                val newSession = sessionStore.currentSession
                val adj = PlayerUiLogic.findAdjacentEpisodes(
                    episodesQueue = newSession?.episodesQueue.orEmpty(),
                    currentEpisodeId = newSession?.episodeId
                )
                _uiState.update {
                    it.copy(
                        session = newSession,
                        previousEpisode = adj.previous,
                        nextEpisode = adj.next,
                        isResolvingNextEpisode = false,
                        playbackError = null,
                        videoQualityBadge = null
                    )
                }

                playerEngine.playSource(
                    source = resolved.streams.first(),
                    externalSubtitles = resolved.subtitles,
                    resumePositionMs = resumeMs
                )
                playerEngine.setPlaybackSpeed(_uiState.value.playbackSpeed)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isResolvingNextEpisode = false,
                        isBuffering = false,
                        playbackError = err.message ?: "تعذر تحميل الحلقة التالية."
                    )
                }
            }
        }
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
