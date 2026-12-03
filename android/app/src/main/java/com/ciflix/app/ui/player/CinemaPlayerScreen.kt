package com.ciflix.app.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.player.SelectableTrackOption
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSurface
import kotlinx.coroutines.delay

@Composable
fun CinemaPlayerScreen(
    title: String,
    player: ExoPlayer,
    sources: List<StreamSource> = emptyList(),
    selectedSourceIndex: Int = 0,
    isBuffering: Boolean = false,
    playbackError: String? = null,
    currentTracks: Tracks = Tracks.EMPTY,
    videoTrackOptions: List<SelectableTrackOption> = emptyList(),
    audioTrackOptions: List<SelectableTrackOption> = emptyList(),
    subtitleTrackOptions: List<SelectableTrackOption> = emptyList(),
    onSelectSource: (Int) -> Unit = {},
    onSelectTrack: (SelectableTrackOption) -> Unit = {},
    onToggleSubtitles: (Boolean) -> Unit = {},
    onRetry: () -> Unit = {},
    onBack: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var totalDur by remember { mutableLongStateOf(1L) }
    var showTrackPanel by remember { mutableStateOf<String?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var isLandscapeFullscreen by remember { mutableStateOf(true) }

    // Immersive fullscreen & orientation handling
    DisposableEffect(isLandscapeFullscreen) {
        val activity = context as? Activity
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = if (isLandscapeFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            val act = context as? Activity
            if (act != null) {
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, locked, showTrackPanel) {
        if (controlsVisible && isPlaying && !locked && showTrackPanel == null) {
            delay(4_000)
            controlsVisible = false
        }
    }

    LaunchedEffect(player) {
        while (true) {
            isPlaying = player.isPlaying
            currentPos = player.currentPosition.coerceAtLeast(0L)
            totalDur = player.duration.coerceAtLeast(1L)
            if (currentPos > 2_000L) {
                onSaveProgress(currentPos, totalDur)
            }
            delay(1_000)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (showTrackPanel != null) {
                        showTrackPanel = null
                    } else {
                        controlsVisible = !controlsVisible
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== player) {
                        view.player = player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && playbackError == null) {
                CircularProgressIndicator(
                    color = CifliXAmber,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (playbackError != null) {
                Surface(
                    color = CifliXSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = playbackError,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                            ) {
                                Text("إعادة المحاولة", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = {
                                onSaveProgress(currentPos, totalDur)
                                onBack()
                            }) {
                                Text("رجوع", color = Color.White)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !locked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { isLandscapeFullscreen = !isLandscapeFullscreen }) {
                                Text(if (isLandscapeFullscreen) "تدوير" else "ملء الشاشة", color = Color.White)
                            }
                            Button(
                                onClick = { locked = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22222A))
                            ) {
                                Text("قفل", color = Color.White)
                            }
                            Button(
                                onClick = {
                                    onSaveProgress(currentPos, totalDur)
                                    onBack()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                            ) {
                                Text("رجوع", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Bottom controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(formatTimeMs(currentPos), color = Color.White, style = MaterialTheme.typography.labelMedium)
                            Text(formatTimeMs(totalDur), color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = currentPos.toFloat(),
                            onValueChange = { player.seekTo(it.toLong()) },
                            valueRange = 0f..totalDur.coerceAtLeast(1L).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = CifliXOrange,
                                activeTrackColor = CifliXAmber
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { player.seekTo((currentPos - 10_000L).coerceAtLeast(0L)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E26))
                                ) {
                                    Text("-10ث", color = Color.White)
                                }
                                Button(
                                    onClick = { if (player.isPlaying) player.pause() else player.play() },
                                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                                ) {
                                    Text(if (isPlaying) "إيقاف" else "تشغيل", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { player.seekTo((currentPos + 10_000L).coerceAtMost(totalDur)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1E26))
                                ) {
                                    Text("+10ث", color = Color.White)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { showTrackPanel = "quality" }) {
                                    Text("الجودة", color = CifliXAmber)
                                }
                                TextButton(onClick = { showTrackPanel = "audio" }) {
                                    Text("الصوت", color = Color.White)
                                }
                                TextButton(onClick = { showTrackPanel = "subtitles" }) {
                                    Text("الترجمة", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            if (locked) {
                Button(
                    onClick = { locked = false },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                ) {
                    Text("فتح القفل", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            if (showTrackPanel != null) {
                Surface(
                    color = CifliXSurface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(0.45f)
                    ) {
                        val header = when (showTrackPanel) {
                            "quality" -> "المصدر والجودة"
                            "audio" -> "المسارات الصوتية"
                            else -> "الترجمة"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(header, color = CifliXAmber, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showTrackPanel = null }) {
                                Text("إغلاق", color = Color.White)
                            }
                        }

                        if (showTrackPanel == "subtitles") {
                            TextButton(onClick = {
                                subtitlesEnabled = !subtitlesEnabled
                                onToggleSubtitles(subtitlesEnabled)
                            }) {
                                Text(
                                    if (subtitlesEnabled) "إيقاف الترجمة" else "تفعيل الترجمة",
                                    color = CifliXOrange
                                )
                            }
                        }

                        LazyColumn {
                            when (showTrackPanel) {
                                "quality" -> {
                                    itemsIndexed(sources) { idx, src ->
                                        TextButton(
                                            onClick = {
                                                onSelectSource(idx)
                                                showTrackPanel = null
                                            }
                                        ) {
                                            val mark = if (idx == selectedSourceIndex) "✓ " else ""
                                            Text(
                                                "$mark${src.title} (${src.quality ?: src.container.name})",
                                                color = if (idx == selectedSourceIndex) CifliXAmber else Color.White
                                            )
                                        }
                                    }
                                    itemsIndexed(videoTrackOptions) { _, opt ->
                                        TextButton(onClick = {
                                            onSelectTrack(opt)
                                            showTrackPanel = null
                                        }) {
                                            val mark = if (opt.selected) "✓ " else ""
                                            Text(
                                                "$mark${opt.label}",
                                                color = if (opt.selected) CifliXAmber else Color.LightGray
                                            )
                                        }
                                    }
                                }
                                "audio" -> {
                                    itemsIndexed(audioTrackOptions) { _, opt ->
                                        TextButton(onClick = {
                                            onSelectTrack(opt)
                                            showTrackPanel = null
                                        }) {
                                            val mark = if (opt.selected) "✓ " else ""
                                            Text(
                                                "$mark${opt.label}",
                                                color = if (opt.selected) CifliXAmber else Color.White
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    itemsIndexed(subtitleTrackOptions) { _, opt ->
                                        TextButton(onClick = {
                                            onSelectTrack(opt)
                                            showTrackPanel = null
                                        }) {
                                            val mark = if (opt.selected) "✓ " else ""
                                            Text(
                                                "$mark${opt.label}",
                                                color = if (opt.selected) CifliXAmber else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
