package com.ciflix.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ciflix.app.LocalPipController
import com.ciflix.app.ui.theme.CifliXBlack
import com.ciflix.app.ui.theme.CifliXTextPrimary

@Composable
fun PlayerRouteScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val player = remember { viewModel.initPlayer() }
    val session = state.session
    val pipController = LocalPipController.current

    LaunchedEffect(state.isPlaying) {
        pipController?.setActivePlayerPlaying(state.isPlaying)
    }

    DisposableEffect(pipController) {
        onDispose {
            pipController?.setActivePlayerPlaying(false)
        }
    }

    if (player == null || session == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CifliXBlack),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("لا توجد جلسة تشغيل صالحة.", color = CifliXTextPrimary)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack) {
                Text("رجوع")
            }
        }
        return
    }

    CinemaPlayerScreen(
        title = session.title,
        episodeBadge = if (session.season != null && session.episode != null) {
            "الموسم ${session.season} · الحلقة ${session.episode}"
        } else {
            null
        },
        player = player,
        sources = session.sources,
        selectedSourceIndex = session.selectedSourceIndex,
        episodesQueue = session.episodesQueue,
        currentEpisodeId = session.episodeId,
        previousEpisode = state.previousEpisode,
        nextEpisode = state.nextEpisode,
        autoPlayNextEnabled = state.autoPlayNextEnabled,
        showNextEpisodePrompt = state.showNextEpisodePrompt,
        isResolvingNextEpisode = state.isResolvingNextEpisode,
        isBuffering = state.isBuffering,
        playbackError = state.playbackError,
        playbackSpeed = state.playbackSpeed,
        videoQualityBadge = state.videoQualityBadge,
        videoTrackOptions = state.videoOptions,
        audioTrackOptions = state.audioOptions,
        subtitleTrackOptions = state.subtitleOptions,
        isInPipMode = pipController?.isInPipMode() == true,
        isPipSupported = pipController?.isSupported == true,
        onEnterPip = { pipController?.enterPip() },
        onSelectSource = viewModel::selectSource,
        onSelectTrack = viewModel::selectTrack,
        onClearVideoQuality = viewModel::clearVideoQualityOverride,
        onToggleSubtitles = viewModel::toggleSubtitles,
        onChangePlaybackSpeed = viewModel::setPlaybackSpeed,
        onPlayPreviousEpisode = viewModel::playPreviousEpisode,
        onPlayNextEpisode = viewModel::playNextEpisode,
        onSelectEpisode = viewModel::playEpisode,
        onDismissNextEpisodePrompt = viewModel::dismissNextEpisodePrompt,
        onRetry = viewModel::retryPlayback,
        onBack = onBack,
        onSaveProgress = viewModel::saveProgress
    )
}
