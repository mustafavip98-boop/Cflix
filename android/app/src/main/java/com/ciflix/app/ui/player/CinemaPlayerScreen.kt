package com.ciflix.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.player.PlayerGestureKind
import com.ciflix.app.player.PlayerUiLogic
import com.ciflix.app.player.SelectableTrackOption
import com.ciflix.app.player.VideoResizeMode
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class PlayerPanelTab(val titleAr: String) {
    QUALITY("المصادر والجودة"),
    AUDIO("المسارات الصوتية"),
    SUBTITLES("الترجمة"),
    SPEED("سرعة التشغيل"),
    EPISODES("الحلقات")
}

@OptIn(UnstableApi::class)
@Composable
fun CinemaPlayerScreen(
    title: String,
    episodeBadge: String? = null,
    player: ExoPlayer,
    sources: List<StreamSource> = emptyList(),
    selectedSourceIndex: Int = 0,
    episodesQueue: List<EpisodeItem> = emptyList(),
    currentEpisodeId: String? = null,
    previousEpisode: EpisodeItem? = null,
    nextEpisode: EpisodeItem? = null,
    autoPlayNextEnabled: Boolean = true,
    showNextEpisodePrompt: Boolean = false,
    isResolvingNextEpisode: Boolean = false,
    isBuffering: Boolean = false,
    playbackError: String? = null,
    playbackSpeed: Float = 1.0f,
    videoQualityBadge: String? = null,
    videoTrackOptions: List<SelectableTrackOption> = emptyList(),
    audioTrackOptions: List<SelectableTrackOption> = emptyList(),
    subtitleTrackOptions: List<SelectableTrackOption> = emptyList(),
    isInPipMode: Boolean = false,
    isPipSupported: Boolean = false,
    onEnterPip: () -> Unit = {},
    onSelectSource: (Int) -> Unit = {},
    onSelectTrack: (SelectableTrackOption) -> Unit = {},
    onClearVideoQuality: () -> Unit = {},
    onToggleSubtitles: (Boolean) -> Unit = {},
    onChangePlaybackSpeed: (Float) -> Unit = {},
    onPlayPreviousEpisode: () -> Unit = {},
    onPlayNextEpisode: () -> Unit = {},
    onSelectEpisode: (EpisodeItem) -> Unit = {},
    onDismissNextEpisodePrompt: () -> Unit = {},
    onRetry: () -> Unit = {},
    onBack: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var showUnlockChip by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var bufferedPos by remember { mutableLongStateOf(0L) }
    var totalDur by remember { mutableLongStateOf(1L) }

    var isScrubbingSlider by remember { mutableStateOf(false) }
    var sliderPreviewMs by remember { mutableLongStateOf(0L) }

    var activePanel by remember { mutableStateOf<PlayerPanelTab?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var isLandscapeFullscreen by remember { mutableStateOf(true) }
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }

    // Gesture states
    var activeGesture by remember { mutableStateOf(PlayerGestureKind.NONE) }
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current in 0.05f..1.0f) current else 0.55f)
    }
    var volumeFraction by remember {
        val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 5
        val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        mutableFloatStateOf(cur.toFloat() / max.toFloat())
    }
    var gestureSeekTargetMs by remember { mutableLongStateOf(0L) }
    var gestureSeekStartMs by remember { mutableLongStateOf(0L) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }
    var nextCountdownSec by remember { mutableIntStateOf(5) }

    // Immersive fullscreen, orientation & brightness cleanup
    DisposableEffect(isLandscapeFullscreen, isInPipMode) {
        if (activity != null && !isInPipMode) {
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
            if (activity != null && !isInPipMode) {
                val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                val attrs = act.window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                act.window.attributes = attrs
            }
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, locked, activePanel, isScrubbingSlider) {
        if (controlsVisible && isPlaying && !locked && activePanel == null && !isScrubbingSlider) {
            delay(4_000)
            controlsVisible = false
        }
    }

    LaunchedEffect(locked, showUnlockChip) {
        if (locked && showUnlockChip) {
            delay(2_500)
            showUnlockChip = false
        }
    }

    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(750)
            doubleTapFeedback = null
        }
    }

    LaunchedEffect(showNextEpisodePrompt, nextEpisode?.id, autoPlayNextEnabled) {
        if (showNextEpisodePrompt && nextEpisode != null && autoPlayNextEnabled) {
            nextCountdownSec = 5
            while (nextCountdownSec > 0) {
                delay(1_000)
                nextCountdownSec -= 1
            }
            if (showNextEpisodePrompt) {
                onPlayNextEpisode()
            }
        }
    }

    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            isPlaying = player.isPlaying
            if (!isScrubbingSlider) {
                currentPos = player.currentPosition.coerceAtLeast(0L)
            }
            bufferedPos = player.bufferedPosition.coerceAtLeast(0L)
            totalDur = player.duration.coerceAtLeast(1L)
            tick++
            if (tick % 4 == 0 && currentPos > 2_000L) {
                onSaveProgress(currentPos, totalDur)
            }
            delay(250)
        }
    }

    val activeSource = sources.getOrNull(selectedSourceIndex)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Video Surface
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                        this.resizeMode = resizeMode.resizeModeInt
                        this.keepScreenOn = isPlaying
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
                    if (view.resizeMode != resizeMode.resizeModeInt) {
                        view.resizeMode = resizeMode.resizeModeInt
                    }
                    view.keepScreenOn = isPlaying
                },
                modifier = Modifier.fillMaxSize()
            )

            // Gesture Interaction Layer (only when not in PiP)
            if (!isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(locked, activePanel, totalDur) {
                            detectTapGestures(
                                onTap = {
                                    when {
                                        locked -> showUnlockChip = !showUnlockChip
                                        activePanel != null -> activePanel = null
                                        else -> controlsVisible = !controlsVisible
                                    }
                                },
                                onDoubleTap = { offset ->
                                    if (locked || activePanel != null) return@detectTapGestures
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val pos = player.currentPosition.coerceAtLeast(0L)
                                    val dur = player.duration.coerceAtLeast(1L)
                                    when {
                                        offset.x < w * 0.34f -> {
                                            val target = (pos - 10_000L).coerceAtLeast(0L)
                                            player.seekTo(target)
                                            currentPos = target
                                            doubleTapFeedback = "-10ث"
                                        }
                                        offset.x > w * 0.66f -> {
                                            val target = (pos + 10_000L).coerceAtMost(dur)
                                            player.seekTo(target)
                                            currentPos = target
                                            doubleTapFeedback = "+10ث"
                                        }
                                        else -> {
                                            if (player.isPlaying) player.pause() else player.play()
                                            controlsVisible = true
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(locked, activePanel, totalDur) {
                            if (locked || activePanel != null) return@pointerInput
                            var accX = 0f
                            var accY = 0f
                            var startX = 0f
                            var detectedKind = PlayerGestureKind.NONE
                            var startBrightness = brightnessLevel
                            var startVolume = volumeFraction
                            var startSeekPos = 0L

                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    accX = 0f
                                    accY = 0f
                                    startX = startOffset.x
                                    detectedKind = PlayerGestureKind.NONE
                                    startBrightness = brightnessLevel
                                    val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 5
                                    val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                                    startVolume = curVol.toFloat() / maxVol.toFloat()
                                    volumeFraction = startVolume
                                    startSeekPos = player.currentPosition.coerceAtLeast(0L)
                                    gestureSeekStartMs = startSeekPos
                                    gestureSeekTargetMs = startSeekPos
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accX += dragAmount.x
                                    accY += dragAmount.y

                                    if (detectedKind == PlayerGestureKind.NONE) {
                                        if (hypot(accX, accY) > 18f) {
                                            detectedKind = if (abs(accX) > abs(accY) * 1.15f) {
                                                PlayerGestureKind.SEEK
                                            } else if (startX < size.width * 0.5f) {
                                                PlayerGestureKind.BRIGHTNESS
                                            } else {
                                                PlayerGestureKind.VOLUME
                                            }
                                            activeGesture = detectedKind
                                        }
                                    }

                                    when (detectedKind) {
                                        PlayerGestureKind.BRIGHTNESS -> {
                                            val next = PlayerUiLogic.computeAdjustedBrightness(
                                                startBrightness = startBrightness,
                                                dragDeltaY = accY,
                                                containerHeightPx = size.height.toFloat()
                                            )
                                            brightnessLevel = next
                                            activity?.let { act ->
                                                val lp = act.window.attributes
                                                lp.screenBrightness = next
                                                act.window.attributes = lp
                                            }
                                        }
                                        PlayerGestureKind.VOLUME -> {
                                            val next = PlayerUiLogic.computeAdjustedVolume(
                                                startVolumeFraction = startVolume,
                                                dragDeltaY = accY,
                                                containerHeightPx = size.height.toFloat()
                                            )
                                            volumeFraction = next
                                            audioManager?.let { am ->
                                                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                val targetIdx = (next * max).roundToInt().coerceIn(0, max)
                                                am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
                                            }
                                        }
                                        PlayerGestureKind.SEEK -> {
                                            val dur = player.duration.coerceAtLeast(1L)
                                            val target = PlayerUiLogic.computeScrubTargetMs(
                                                startPositionMs = startSeekPos,
                                                durationMs = dur,
                                                dragDeltaX = accX,
                                                containerWidthPx = size.width.toFloat()
                                            )
                                            gestureSeekTargetMs = target
                                        }
                                        PlayerGestureKind.NONE -> Unit
                                    }
                                },
                                onDragEnd = {
                                    if (detectedKind == PlayerGestureKind.SEEK) {
                                        player.seekTo(gestureSeekTargetMs)
                                        currentPos = gestureSeekTargetMs
                                    }
                                    detectedKind = PlayerGestureKind.NONE
                                    activeGesture = PlayerGestureKind.NONE
                                },
                                onDragCancel = {
                                    detectedKind = PlayerGestureKind.NONE
                                    activeGesture = PlayerGestureKind.NONE
                                }
                            )
                        }
                )
            }

            // Buffering Spinner
            if ((isBuffering || isResolvingNextEpisode) && playbackError == null && !isInPipMode) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = CifliXAmber)
                    if (isResolvingNextEpisode) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "جاري تجهيز الحلقة التالية...",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Gesture HUD Overlays
            if (!isInPipMode && activeGesture != PlayerGestureKind.NONE) {
                GestureHudOverlay(
                    gestureKind = activeGesture,
                    brightnessLevel = brightnessLevel,
                    volumeFraction = volumeFraction,
                    seekTargetMs = gestureSeekTargetMs,
                    seekStartMs = gestureSeekStartMs,
                    totalDurationMs = totalDur,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Double Tap Seek Feedback Badge
            AnimatedVisibility(
                visible = !isInPipMode && doubleTapFeedback != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.76f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = doubleTapFeedback.orEmpty(),
                        color = CifliXAmber,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                }
            }

            // Playback Error Card
            if (playbackError != null && !isInPipMode) {
                Surface(
                    color = CifliXSurface.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CifliXCardBorder),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = playbackError,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إعادة المحاولة", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            if (sources.size > 1) {
                                OutlinedButton(onClick = { activePanel = PlayerPanelTab.QUALITY }) {
                                    Text("تبديل المصدر", color = CifliXAmber)
                                }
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

            // Next Episode Countdown / Prompt Overlay
            AnimatedVisibility(
                visible = !isInPipMode && showNextEpisodePrompt && nextEpisode != null && playbackError == null && !isResolvingNextEpisode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp, bottom = 92.dp)
            ) {
                val nextEp = nextEpisode
                if (nextEp != null) {
                    Surface(
                        color = CifliXSurface.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.widthIn(min = 260.dp, max = 360.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (autoPlayNextEnabled) {
                                    "الحلقة التالية خلال $nextCountdownSec ث"
                                } else {
                                    "الحلقة التالية جاهزة"
                                },
                                color = CifliXAmber,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "م${nextEp.season} ح${nextEp.episode} · ${nextEp.title}",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = onPlayNextEpisode,
                                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تشغيل الآن", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onDismissNextEpisodePrompt) {
                                    Text("إلغاء", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Main Cinema Controls Overlay
            AnimatedVisibility(
                visible = !isInPipMode && controlsVisible && !locked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Gradient Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.90f), Color.Transparent)
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = {
                                    onSaveProgress(currentPos, totalDur)
                                    onBack()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "رجوع",
                                    tint = Color.White
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subMeta = listOfNotNull(
                                    episodeBadge,
                                    videoQualityBadge ?: activeSource?.quality,
                                    activeSource?.container?.name
                                ).joinToString(" · ")
                                if (subMeta.isNotBlank()) {
                                    Text(
                                        text = subMeta,
                                        color = CifliXAmber,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerTopActionChip(
                                icon = Icons.Rounded.AspectRatio,
                                label = resizeMode.labelAr,
                                onClick = { resizeMode = resizeMode.next() }
                            )
                            if (isPipSupported) {
                                IconButton(onClick = onEnterPip) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "صورة داخل صورة",
                                        tint = Color.White
                                    )
                                }
                            }
                            IconButton(onClick = { isLandscapeFullscreen = !isLandscapeFullscreen }) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenRotation,
                                    contentDescription = "تدوير الشاشة",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = {
                                locked = true
                                showUnlockChip = true
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "قفل الشاشة",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    // Center Transport Row
                    if (!isBuffering && playbackError == null && !isResolvingNextEpisode) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(26.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (previousEpisode != null) {
                                Surface(
                                    onClick = onPlayPreviousEpisode,
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.56f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "الحلقة السابقة",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = {
                                    val target = (currentPos - 10_000L).coerceAtLeast(0L)
                                    player.seekTo(target)
                                    currentPos = target
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.56f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay10,
                                        contentDescription = "ترجيع 10 ثواني",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { if (player.isPlaying) player.pause() else player.play() },
                                shape = CircleShape,
                                color = CifliXAmber,
                                shadowElevation = 10.dp,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "إيقاف" else "تشغيل",
                                        tint = Color.Black,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    val target = (currentPos + 10_000L).coerceAtMost(totalDur)
                                    player.seekTo(target)
                                    currentPos = target
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.56f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Forward10,
                                        contentDescription = "تقديم 10 ثواني",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            if (nextEpisode != null) {
                                Surface(
                                    onClick = onPlayNextEpisode,
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.56f),
                                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "الحلقة التالية",
                                            tint = CifliXAmber,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Gradient Scrubbing & Cinema Actions Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.94f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        val displayPos = if (isScrubbingSlider) sliderPreviewMs else currentPos
                        val bufferedFraction = (bufferedPos.toFloat() / totalDur.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = PlayerUiLogic.formatDurationMs(displayPos),
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "${PlayerUiLogic.formatRemainingMs(displayPos, totalDur)}  (${PlayerUiLogic.formatDurationMs(totalDur)})",
                                color = CifliXTextSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            LinearProgressIndicator(
                                progress = { bufferedFraction },
                                color = Color.White.copy(alpha = 0.28f),
                                trackColor = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                            )
                            Slider(
                                value = displayPos.toFloat().coerceIn(0f, totalDur.coerceAtLeast(1L).toFloat()),
                                onValueChange = { value ->
                                    isScrubbingSlider = true
                                    sliderPreviewMs = value.toLong()
                                },
                                onValueChangeFinished = {
                                    player.seekTo(sliderPreviewMs)
                                    currentPos = sliderPreviewMs
                                    isScrubbingSlider = false
                                },
                                valueRange = 0f..totalDur.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = CifliXOrange,
                                    activeTrackColor = CifliXAmber,
                                    inactiveTrackColor = Color.Transparent
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PlayerBottomChipButton(
                                    icon = Icons.Rounded.Speed,
                                    label = PlayerUiLogic.formatSpeedLabel(playbackSpeed),
                                    highlighted = playbackSpeed != 1.0f,
                                    onClick = { activePanel = PlayerPanelTab.SPEED }
                                )
                                PlayerBottomChipButton(
                                    icon = Icons.Rounded.HighQuality,
                                    label = "الجودة والمصدر",
                                    highlighted = false,
                                    onClick = { activePanel = PlayerPanelTab.QUALITY }
                                )
                                PlayerBottomChipButton(
                                    icon = Icons.Rounded.Audiotrack,
                                    label = "الصوت",
                                    highlighted = false,
                                    onClick = { activePanel = PlayerPanelTab.AUDIO }
                                )
                                PlayerBottomChipButton(
                                    icon = Icons.Rounded.Subtitles,
                                    label = "الترجمة",
                                    highlighted = subtitlesEnabled && subtitleTrackOptions.isNotEmpty(),
                                    onClick = { activePanel = PlayerPanelTab.SUBTITLES }
                                )
                            }

                            if (episodesQueue.isNotEmpty()) {
                                PlayerBottomChipButton(
                                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    label = "الحلقات (${episodesQueue.size})",
                                    highlighted = false,
                                    onClick = { activePanel = PlayerPanelTab.EPISODES }
                                )
                            }
                        }
                    }
                }
            }

            // Locked Touch Mode Chip
            AnimatedVisibility(
                visible = !isInPipMode && locked && showUnlockChip,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(20.dp)
            ) {
                Button(
                    onClick = { locked = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("فتح القفل", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            // Side / Drawer Options Panel
            AnimatedVisibility(
                visible = !isInPipMode && activePanel != null,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(14.dp)
            ) {
                val panel = activePanel
                if (panel != null) {
                    Surface(
                        color = CifliXSurface.copy(alpha = 0.97f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, CifliXCardBorder),
                        modifier = Modifier
                            .widthIn(min = 270.dp, max = 380.dp)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = panel.titleAr,
                                    color = CifliXAmber,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { activePanel = null }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                                }
                            }
                            HorizontalDivider(color = CifliXCardBorder, modifier = Modifier.padding(vertical = 8.dp))

                            when (panel) {
                                PlayerPanelTab.SPEED -> {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        itemsIndexed(PlayerUiLogic.PLAYBACK_SPEEDS) { _, speed ->
                                            val selected = abs(playbackSpeed - speed) < 0.01f
                                            PanelOptionRow(
                                                label = if (speed == 1.0f) "1.0x (عادي)" else PlayerUiLogic.formatSpeedLabel(speed),
                                                selected = selected,
                                                onClick = {
                                                    onChangePlaybackSpeed(speed)
                                                    activePanel = null
                                                }
                                            )
                                        }
                                    }
                                }
                                PlayerPanelTab.QUALITY -> {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (sources.isNotEmpty()) {
                                            item {
                                                Text(
                                                    text = "المصادر المتاحة",
                                                    color = CifliXTextSecondary,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )
                                            }
                                            itemsIndexed(sources) { idx, src ->
                                                PanelOptionRow(
                                                    label = "${src.title} (${src.quality ?: src.container.name})",
                                                    subtitle = src.pluginName,
                                                    selected = idx == selectedSourceIndex,
                                                    onClick = {
                                                        onSelectSource(idx)
                                                        activePanel = null
                                                    }
                                                )
                                            }
                                        }
                                        if (videoTrackOptions.isNotEmpty()) {
                                            item {
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = "دقة البث الحالية",
                                                    color = CifliXTextSecondary,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )
                                            }
                                            item {
                                                PanelOptionRow(
                                                    label = "تلقائي (ABR)",
                                                    selected = videoTrackOptions.none { it.selected } || videoQualityBadge == null,
                                                    onClick = {
                                                        onClearVideoQuality()
                                                        activePanel = null
                                                    }
                                                )
                                            }
                                            itemsIndexed(videoTrackOptions) { _, opt ->
                                                PanelOptionRow(
                                                    label = opt.label,
                                                    selected = opt.selected,
                                                    onClick = {
                                                        onSelectTrack(opt)
                                                        activePanel = null
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                PlayerPanelTab.AUDIO -> {
                                    if (audioTrackOptions.isEmpty()) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("يحتوي هذا البث على مسار صوتي واحد فقط.", color = CifliXTextSecondary)
                                        }
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            itemsIndexed(audioTrackOptions) { _, opt ->
                                                PanelOptionRow(
                                                    label = opt.label,
                                                    selected = opt.selected,
                                                    onClick = {
                                                        onSelectTrack(opt)
                                                        activePanel = null
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                PlayerPanelTab.SUBTITLES -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("عرض الترجمة", color = Color.White, fontWeight = FontWeight.Medium)
                                        Switch(
                                            checked = subtitlesEnabled,
                                            onCheckedChange = { enabled ->
                                                subtitlesEnabled = enabled
                                                onToggleSubtitles(enabled)
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.Black,
                                                checkedTrackColor = CifliXAmber
                                            )
                                        )
                                    }
                                    if (subtitleTrackOptions.isEmpty()) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("لا توجد مسارات ترجمة متاحة لهذا المصدر.", color = CifliXTextSecondary)
                                        }
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            itemsIndexed(subtitleTrackOptions) { _, opt ->
                                                PanelOptionRow(
                                                    label = opt.label,
                                                    selected = opt.selected && subtitlesEnabled,
                                                    onClick = {
                                                        subtitlesEnabled = true
                                                        onSelectTrack(opt)
                                                        activePanel = null
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                PlayerPanelTab.EPISODES -> {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        itemsIndexed(episodesQueue) { _, ep ->
                                            val isCur = ep.id == currentEpisodeId
                                            PanelOptionRow(
                                                label = "م${ep.season} ح${ep.episode} · ${ep.title}",
                                                subtitle = ep.runtimeMinutes?.let { "$it دقيقة" },
                                                selected = isCur,
                                                onClick = {
                                                    if (!isCur) {
                                                        onSelectEpisode(ep)
                                                    }
                                                    activePanel = null
                                                }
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

@Composable
private fun GestureHudOverlay(
    gestureKind: PlayerGestureKind,
    brightnessLevel: Float,
    volumeFraction: Float,
    seekTargetMs: Long,
    seekStartMs: Long,
    totalDurationMs: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.78f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (gestureKind) {
                PlayerGestureKind.BRIGHTNESS -> {
                    val pct = (brightnessLevel * 100f).roundToInt().coerceIn(5, 100)
                    Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = CifliXAmber, modifier = Modifier.size(28.dp))
                    Text("السطوع $pct%", color = Color.White, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(
                        progress = { brightnessLevel.coerceIn(0f, 1f) },
                        color = CifliXAmber,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .width(120.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
                PlayerGestureKind.VOLUME -> {
                    val pct = (volumeFraction * 100f).roundToInt().coerceIn(0, 100)
                    Icon(
                        imageVector = if (pct == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = CifliXAmber,
                        modifier = Modifier.size(28.dp)
                    )
                    Text("الصوت $pct%", color = Color.White, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(
                        progress = { volumeFraction.coerceIn(0f, 1f) },
                        color = CifliXAmber,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .width(120.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
                PlayerGestureKind.SEEK -> {
                    val deltaMs = seekTargetMs - seekStartMs
                    Text(
                        text = PlayerUiLogic.formatDurationMs(seekTargetMs),
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${PlayerUiLogic.formatSeekDeltaBadge(deltaMs)}  ·  ${PlayerUiLogic.formatDurationMs(totalDurationMs)}",
                        color = CifliXAmber,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                PlayerGestureKind.NONE -> Unit
            }
        }
    }
}

@Composable
private fun PlayerTopActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PlayerBottomChipButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) CifliXAmber else Color.White,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = if (highlighted) CifliXAmber else Color.White,
            fontSize = 12.sp,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun PanelOptionRow(
    label: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CifliXAmber.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CifliXAmber.copy(alpha = 0.6f) else Color.Transparent
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = if (selected) CifliXAmber else Color.White,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = CifliXTextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "محدد",
                    tint = CifliXAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
