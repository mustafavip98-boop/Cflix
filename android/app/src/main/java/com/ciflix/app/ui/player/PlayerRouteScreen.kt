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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        player = player,
        sources = session.sources,
        selectedSourceIndex = session.selectedSourceIndex,
        isBuffering = state.isBuffering,
        playbackError = state.playbackError,
        currentTracks = state.currentTracks,
        videoTrackOptions = state.videoOptions,
        audioTrackOptions = state.audioOptions,
        subtitleTrackOptions = state.subtitleOptions,
        onSelectSource = viewModel::selectSource,
        onSelectTrack = viewModel::selectTrack,
        onToggleSubtitles = viewModel::toggleSubtitles,
        onRetry = viewModel::retryPlayback,
        onBack = onBack,
        onSaveProgress = viewModel::saveProgress
    )
}
