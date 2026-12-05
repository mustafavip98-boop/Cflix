package com.ciflix.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.media.AudioManager
import android.util.TypedValue
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.ciflix.app.R
import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.player.PlayerGestureKind
import com.ciflix.app.player.PlayerUiLogic
import com.ciflix.app.player.SelectableTrackOption
import com.ciflix.app.player.SubtitleSizePreset
import com.ciflix.app.player.VideoResizeMode
import com.ciflix.app.ui.theme.CifliXAmber
import com.ciflix.app.ui.theme.CifliXCardBorder
import com.ciflix.app.ui.theme.CifliXOrange
import com.ciflix.app.ui.theme.CifliXSurface
import com.ciflix.app.ui.theme.CifliXSurfaceElevated
import com.ciflix.app.ui.theme.CifliXTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class PlayerPanelTab(val titleAr: String, val shortLabelAr: String) {
    QUALITY("المصادر والجودة", "الجودة"),
    AUDIO("المسارات الصوتية", "الصوت"),
    SUBTITLES("الترجمة", "الترجمة"),
    SPEED("سرعة التشغيل", "السرعة"),
    EPISODES("الحلقات", "الحلقات")
}

private enum class DoubleTapSide {
    LEFT_REWIND,
    RIGHT_FORWARD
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
    var subtitleSizePreset by remember { mutableStateOf(SubtitleSizePreset.MEDIUM) }
    val subtitlePositionPreferences = remember(context) {
        context.getSharedPreferences("ciflix_player_preferences", Context.MODE_PRIVATE)
    }
    var subtitleVerticalPosition by remember {
        mutableFloatStateOf(
            subtitlePositionPreferences.getFloat("subtitle_vertical_position", 0.12f)
                .coerceIn(0.03f, 0.38f)
        )
    }
    var isSubtitleDragActive by remember { mutableStateOf(false) }
    var activePlayerView by remember { mutableStateOf<PlayerView?>(null) }
    var isLandscapeFullscreen by remember { mutableStateOf(true) }
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }
    var resizeBadgeText by remember { mutableStateOf<String?>(null) }

    // Gesture & tactile feedback states
    var activeGesture by remember { mutableStateOf(PlayerGestureKind.NONE) }
    var isLongPressSpeedBoost by remember { mutableStateOf(false) }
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
    var doubleTapSide by remember { mutableStateOf<DoubleTapSide?>(null) }
    var doubleTapTapCount by remember { mutableIntStateOf(0) }
    var nextCountdownSec by remember { mutableIntStateOf(5) }

    val subtitleTypeface = remember(context) {
        runCatching {
            ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular)
        }.getOrNull() ?: Typeface.DEFAULT
    }
    val captionStyle = remember(subtitleTypeface) {
        CaptionStyleCompat(
            AndroidColor.WHITE,
            AndroidColor.TRANSPARENT,
            AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            AndroidColor.BLACK,
            subtitleTypeface
        )
    }

    // Intercept hardware Back cleanly when locked or drawer is open
    BackHandler(enabled = !isInPipMode) {
        when {
            locked -> showUnlockChip = true
            activePanel != null -> activePanel = null
            else -> {
                onSaveProgress(currentPos, totalDur)
                onBack()
            }
        }
    }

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

    LaunchedEffect(locked, activePanel) {
        if ((locked || activePanel != null) && isLongPressSpeedBoost) {
            isLongPressSpeedBoost = false
            player.setPlaybackSpeed(playbackSpeed)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, locked, activePanel, isScrubbingSlider) {
        if (controlsVisible && isPlaying && !locked && activePanel == null && !isScrubbingSlider) {
            delay(4_200)
            controlsVisible = false
        }
    }

    LaunchedEffect(locked, showUnlockChip) {
        if (locked && showUnlockChip) {
            delay(2_800)
            showUnlockChip = false
        }
    }

    LaunchedEffect(doubleTapSide, doubleTapTapCount) {
        if (doubleTapSide != null) {
            delay(720)
            doubleTapSide = null
            doubleTapTapCount = 0
        }
    }

    LaunchedEffect(resizeBadgeText) {
        if (resizeBadgeText != null) {
            delay(1_400)
            resizeBadgeText = null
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
            delay(200)
        }
    }

    val activeSource = sources.getOrNull(selectedSourceIndex)

    LaunchedEffect(activePlayerView, subtitleVerticalPosition, subtitleSizePreset, captionStyle) {
        activePlayerView?.subtitleView?.apply {
            setApplyEmbeddedStyles(false)
            setApplyEmbeddedFontSizes(false)
            setStyle(captionStyle)
            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizePreset.sizeSp)
            setBottomPaddingFraction(subtitleVerticalPosition.coerceIn(0.02f, 0.42f))
            invalidate()
            requestLayout()
        }
    }


    // Physical LTR space for video surface, physical gestures, transport buttons, and seek bar
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // 1. Video Surface + Styled Cinema Subtitles
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                        this.resizeMode = resizeMode.resizeModeInt
                        this.keepScreenOn = isPlaying
                        subtitleView?.apply {
                            setApplyEmbeddedStyles(false)
                            setApplyEmbeddedFontSizes(false)
                            setStyle(captionStyle)
                            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizePreset.sizeSp)
                            setBottomPaddingFraction(subtitleVerticalPosition)
                        }
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }.also { createdView ->
                        activePlayerView = createdView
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
                    view.subtitleView?.apply {
                        setApplyEmbeddedStyles(false)
                        setApplyEmbeddedFontSizes(false)
                        setStyle(captionStyle)
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleSizePreset.sizeSp)
                        setBottomPaddingFraction(subtitleVerticalPosition)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // 2. Cinema Gesture Layer (Tap, Double-Tap Seek Zones, Long-Press 2.0x Boost, Drag Brightness/Volume/Seek)
            if (!isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(locked, activePanel, totalDur, playbackSpeed) {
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
                                            val sameSide = doubleTapSide == DoubleTapSide.LEFT_REWIND
                                            val target = PlayerUiLogic.skipClamped(pos, -10_000L, dur)
                                            player.seekTo(target)
                                            currentPos = target
                                            doubleTapSide = DoubleTapSide.LEFT_REWIND
                                            doubleTapTapCount = if (sameSide) doubleTapTapCount + 1 else 1
                                        }
                                        offset.x > w * 0.66f -> {
                                            val sameSide = doubleTapSide == DoubleTapSide.RIGHT_FORWARD
                                            val target = PlayerUiLogic.skipClamped(pos, 10_000L, dur)
                                            player.seekTo(target)
                                            currentPos = target
                                            doubleTapSide = DoubleTapSide.RIGHT_FORWARD
                                            doubleTapTapCount = if (sameSide) doubleTapTapCount + 1 else 1
                                        }
                                        else -> {
                                            if (player.isPlaying) player.pause() else player.play()
                                            controlsVisible = true
                                        }
                                    }
                                },
                                onLongPress = { offset ->
                                    if (!locked && activePanel == null && playbackError == null) {
                                        val inSubtitleZone =
                                            offset.y >= size.height * 0.52f &&
                                            offset.y <= size.height * 0.94f &&
                                            offset.x >= size.width * 0.12f &&
                                            offset.x <= size.width * 0.88f
                                        if (inSubtitleZone && subtitlesEnabled) {
                                            isSubtitleDragActive = true
                                            controlsVisible = false
                                        } else {
                                            isLongPressSpeedBoost = true
                                            player.setPlaybackSpeed(2.0f)
                                        }
                                    }
                                }
                            )
                        }
                        .pointerInput(playbackSpeed, isSubtitleDragActive, subtitleVerticalPosition, subtitlesEnabled) {
                            var previousSubtitlePointerY: Float? = null
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull()
                                    if (isSubtitleDragActive && change != null) {
                                        if (change.pressed) {
                                            val currentY = change.position.y
                                            previousSubtitlePointerY?.let { previousY ->
                                                val deltaY = currentY - previousY
                                                subtitleVerticalPosition =
                                                    (subtitleVerticalPosition - deltaY / size.height.toFloat().coerceAtLeast(1f))
                                                        .coerceIn(0.03f, 0.38f)
                                            }
                                            previousSubtitlePointerY = currentY
                                        } else {
                                            isSubtitleDragActive = false
                                            previousSubtitlePointerY = null
                                            subtitlePositionPreferences.edit()
                                                .putFloat("subtitle_vertical_position", subtitleVerticalPosition)
                                                .apply()
                                        }
                                    }
                                    if (isLongPressSpeedBoost && event.changes.all { !it.pressed }) {
                                        isLongPressSpeedBoost = false
                                        player.setPlaybackSpeed(playbackSpeed)
                                    }
                                }
                            }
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
                                    if (isLongPressSpeedBoost || isSubtitleDragActive) return@detectDragGestures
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

            // 3. Side Double-Tap Seek Arcs (YouTube/Netflix style left/right zones)
            AnimatedVisibility(
                visible = !isInPipMode && doubleTapSide == DoubleTapSide.LEFT_REWIND,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.36f)
            ) {
                DoubleTapSeekZoneOverlay(
                    isForward = false,
                    secondsLabel = "${(doubleTapTapCount.coerceAtLeast(1) * 10)} ث"
                )
            }

            AnimatedVisibility(
                visible = !isInPipMode && doubleTapSide == DoubleTapSide.RIGHT_FORWARD,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.36f)
            ) {
                DoubleTapSeekZoneOverlay(
                    isForward = true,
                    secondsLabel = "${(doubleTapTapCount.coerceAtLeast(1) * 10)} ث"
                )
            }

            // 4. Sleek Edge Vertical Brightness & Volume Meters (unobtrusive!)
            AnimatedVisibility(
                visible = !isInPipMode && activeGesture == PlayerGestureKind.BRIGHTNESS,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 26.dp)
            ) {
                VerticalMeterPill(
                    icon = Icons.Rounded.BrightnessHigh,
                    fraction = brightnessLevel,
                    percent = (brightnessLevel * 100f).roundToInt().coerceIn(5, 100),
                    label = "السطوع"
                )
            }

            AnimatedVisibility(
                visible = !isInPipMode && activeGesture == PlayerGestureKind.VOLUME,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 26.dp)
            ) {
                val pct = (volumeFraction * 100f).roundToInt().coerceIn(0, 100)
                VerticalMeterPill(
                    icon = if (pct == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    fraction = volumeFraction,
                    percent = pct,
                    label = "الصوت"
                )
            }

            // 5. Horizontal Gesture Seek Top Pill
            AnimatedVisibility(
                visible = !isInPipMode && activeGesture == PlayerGestureKind.SEEK,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
            ) {
                val deltaMs = gestureSeekTargetMs - gestureSeekStartMs
                val progressFrac = (gestureSeekTargetMs.toFloat() / totalDur.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                Surface(
                    color = Color.Black.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = PlayerUiLogic.formatDurationMs(gestureSeekTargetMs),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = PlayerUiLogic.formatSeekDeltaBadge(deltaMs),
                                color = CifliXAmber,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressFrac },
                            color = CifliXAmber,
                            trackColor = Color.White.copy(alpha = 0.20f),
                            modifier = Modifier
                                .width(150.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }

            // 6. Long-Press 2.0x Speed Boost Floating Pill
            AnimatedVisibility(
                visible = !isInPipMode && isLongPressSpeedBoost,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.80f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = null,
                            tint = CifliXAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تسريع مؤقت 2.0x",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 7. Aspect Ratio Toast Pill
            AnimatedVisibility(
                visible = !isInPipMode && resizeBadgeText != null && activeGesture == PlayerGestureKind.NONE,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.76f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                ) {
                    Text(
                        text = "المقاس: ${resizeBadgeText.orEmpty()}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // 8. Buffering Spinner
            if ((isBuffering || isResolvingNextEpisode) && playbackError == null && !isInPipMode) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = CifliXAmber,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    if (isResolvingNextEpisode) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.76f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                            ) {
                                Text(
                                    text = "جاري تجهيز الحلقة التالية...",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 9. Playback Error Card (Arabic RTL)
            if (playbackError != null && !isInPipMode) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(
                        color = CifliXSurface.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, CifliXCardBorder),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .widthIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة المحاولة", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                if (sources.size > 1) {
                                    OutlinedButton(
                                        onClick = { activePanel = PlayerPanelTab.QUALITY },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("تبديل المصدر", color = CifliXAmber)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSaveProgress(currentPos, totalDur)
                                        onBack()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("رجوع", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // 10. Next Episode Countdown / Prompt Overlay (Arabic RTL)
            AnimatedVisibility(
                visible = !isInPipMode && showNextEpisodePrompt && nextEpisode != null && playbackError == null && !isResolvingNextEpisode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 92.dp)
            ) {
                val nextEp = nextEpisode
                if (nextEp != null) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            color = CifliXSurface.copy(alpha = 0.96f),
                            shape = RoundedCornerShape(18.dp),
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
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("تشغيل الآن", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onDismissNextEpisodePrompt,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("إلغاء", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 11. Main Cinema Controls Overlay
            AnimatedVisibility(
                visible = !isInPipMode && controlsVisible && !locked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Gradient Bar (RTL layout for Arabic title & navigation)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)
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
                                GlassIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "رجوع",
                                    onClick = {
                                        onSaveProgress(currentPos, totalDur)
                                        onBack()
                                    }
                                )
                                Spacer(Modifier.width(12.dp))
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
                                    ).joinToString("  •  ")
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlayerTopActionChip(
                                    icon = Icons.Rounded.AspectRatio,
                                    label = resizeMode.labelAr,
                                    onClick = {
                                        val next = resizeMode.next()
                                        resizeMode = next
                                        resizeBadgeText = next.labelAr
                                    }
                                )
                                if (isPipSupported) {
                                    GlassIconButton(
                                        icon = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "صورة داخل صورة",
                                        onClick = onEnterPip
                                    )
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.ScreenRotation,
                                    contentDescription = "تدوير الشاشة",
                                    onClick = { isLandscapeFullscreen = !isLandscapeFullscreen }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Lock,
                                    contentDescription = "قفل الشاشة",
                                    onClick = {
                                        locked = true
                                        showUnlockChip = true
                                    }
                                )
                            }
                        }
                    }

                    // Center Transport Row (Strictly LTR: [Prev] [-10] [Play/Pause] [+10] [Next])
                    if (!isBuffering && playbackError == null && !isResolvingNextEpisode) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (previousEpisode != null) {
                                Surface(
                                    onClick = onPlayPreviousEpisode,
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.50f),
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
                                    val target = PlayerUiLogic.skipClamped(currentPos, -10_000L, totalDur)
                                    player.seekTo(target)
                                    currentPos = target
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.50f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(56.dp)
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
                                shadowElevation = 14.dp,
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
                                    val target = PlayerUiLogic.skipClamped(currentPos, 10_000L, totalDur)
                                    player.seekTo(target)
                                    currentPos = target
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.50f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(56.dp)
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
                                    color = Color.Black.copy(alpha = 0.50f),
                                    border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.55f)),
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

                    // Bottom Gradient Scrubbing (LTR) + Cinema Action Strip (RTL scrollable)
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
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val displayPos = if (isScrubbingSlider) sliderPreviewMs else currentPos

                        // Strictly LTR timeline timestamps & seekbar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = PlayerUiLogic.formatDurationMs(displayPos),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "${PlayerUiLogic.formatRemainingMs(displayPos, totalDur)}  /  ${PlayerUiLogic.formatDurationMs(totalDur)}",
                                color = CifliXTextSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        CinemaSeekBar(
                            positionMs = displayPos,
                            bufferedMs = bufferedPos,
                            durationMs = totalDur,
                            isDragging = isScrubbingSlider,
                            onSeekPreview = { previewMs ->
                                isScrubbingSlider = true
                                sliderPreviewMs = previewMs
                            },
                            onSeekCommit = { finalMs ->
                                player.seekTo(finalMs)
                                currentPos = finalMs
                                isScrubbingSlider = false
                            }
                        )

                        // Non-wrapping RTL horizontal action strip
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item(key = "act_quality") {
                                    PlayerBottomChipButton(
                                        icon = Icons.Rounded.HighQuality,
                                        label = videoQualityBadge?.substringBefore(" ") ?: activeSource?.quality ?: "الجودة",
                                        highlighted = activePanel == PlayerPanelTab.QUALITY,
                                        onClick = { activePanel = PlayerPanelTab.QUALITY }
                                    )
                                }
                                item(key = "act_speed") {
                                    PlayerBottomChipButton(
                                        icon = Icons.Rounded.Speed,
                                        label = PlayerUiLogic.formatSpeedLabel(playbackSpeed),
                                        highlighted = playbackSpeed != 1.0f || activePanel == PlayerPanelTab.SPEED,
                                        onClick = { activePanel = PlayerPanelTab.SPEED }
                                    )
                                }
                                item(key = "act_subtitles") {
                                    PlayerBottomChipButton(
                                        icon = Icons.Rounded.Subtitles,
                                        label = "الترجمة",
                                        highlighted = subtitlesEnabled && subtitleTrackOptions.isNotEmpty(),
                                        onClick = { activePanel = PlayerPanelTab.SUBTITLES }
                                    )
                                }
                                item(key = "act_audio") {
                                    PlayerBottomChipButton(
                                        icon = Icons.Rounded.Audiotrack,
                                        label = "الصوت",
                                        highlighted = activePanel == PlayerPanelTab.AUDIO,
                                        onClick = { activePanel = PlayerPanelTab.AUDIO }
                                    )
                                }
                                if (episodesQueue.isNotEmpty()) {
                                    item(key = "act_episodes") {
                                        PlayerBottomChipButton(
                                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                            label = "الحلقات (${episodesQueue.size})",
                                            highlighted = activePanel == PlayerPanelTab.EPISODES,
                                            onClick = { activePanel = PlayerPanelTab.EPISODES }
                                        )
                                    }
                                    item(key = "act_skip_intro") {
                                        PlayerBottomChipButton(
                                            icon = Icons.Rounded.Bolt,
                                            label = "تخطي +85ث",
                                            highlighted = false,
                                            onClick = {
                                                val target = PlayerUiLogic.skipClamped(currentPos, 85_000L, totalDur)
                                                player.seekTo(target)
                                                currentPos = target
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 12. Locked Touch Mode Chip
            AnimatedVisibility(
                visible = !isInPipMode && locked && showUnlockChip,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(20.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Button(
                        onClick = { locked = false },
                        colors = ButtonDefaults.buttonColors(containerColor = CifliXAmber),
                        shape = RoundedCornerShape(14.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فتح القفل", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 13. Side Frosted Cinema Drawer Scrim
            if (!isInPipMode && activePanel != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { activePanel = null }
                        )
                )
            }

            // 14. Side Frosted Cinema Drawer (Quality / Audio / Subtitles / Speed / Episodes)
            AnimatedVisibility(
                visible = !isInPipMode && activePanel != null,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp, horizontal = 12.dp)
            ) {
                val panel = activePanel
                if (panel != null) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Surface(
                            color = Color(0xF20D0D14),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, CifliXCardBorder),
                            modifier = Modifier
                                .widthIn(min = 290.dp, max = 390.dp)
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
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    IconButton(
                                        onClick = { activePanel = null },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                                    }
                                }

                                // Quick switcher tabs inside the drawer
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                                ) {
                                    val availableTabs = PlayerPanelTab.entries.filter {
                                        it != PlayerPanelTab.EPISODES || episodesQueue.isNotEmpty()
                                    }
                                    items(availableTabs, key = { it.name }) { tab ->
                                        val isTabSelected = tab == panel
                                        Surface(
                                            onClick = { activePanel = tab },
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (isTabSelected) CifliXAmber else Color.White.copy(alpha = 0.06f),
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (isTabSelected) CifliXAmber else Color.White.copy(alpha = 0.12f)
                                            )
                                        ) {
                                            Text(
                                                text = tab.shortLabelAr,
                                                color = if (isTabSelected) Color.Black else Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = CifliXCardBorder, modifier = Modifier.padding(bottom = 10.dp))

                                when (panel) {
                                    PlayerPanelTab.SPEED -> {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            itemsIndexed(PlayerUiLogic.PLAYBACK_SPEEDS) { _, speed ->
                                                val selected = abs(playbackSpeed - speed) < 0.01f
                                                PanelOptionRow(
                                                    label = if (speed == 1.0f) "1.0x (السرعة الطبيعية)" else PlayerUiLogic.formatSpeedLabel(speed),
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
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            if (sources.isNotEmpty()) {
                                                item {
                                                    Text(
                                                        text = "السيرفرات والمصادر المتاحة",
                                                        color = CifliXTextSecondary,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        modifier = Modifier.padding(bottom = 2.dp)
                                                    )
                                                }
                                                itemsIndexed(sources) { idx, src ->
                                                    PanelOptionRow(
                                                        label = src.title,
                                                        subtitle = src.pluginName,
                                                        badgeText = src.quality ?: src.container.name,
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
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = "دقة البث الحالية",
                                                        color = CifliXTextSecondary,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        modifier = Modifier.padding(bottom = 2.dp)
                                                    )
                                                }
                                                item {
                                                    PanelOptionRow(
                                                        label = "تلقائي (ABR)",
                                                        subtitle = "يتكيف تلقائياً مع سرعة الإنترنت",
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
                                                .padding(bottom = 8.dp),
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

                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(
                                                        text = "حجم خط الترجمة",
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "${subtitleSizePreset.labelAr} — ${subtitleSizePreset.sizeSp.toInt()} sp",
                                                        color = CifliXTextSecondary,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SubtitleSizePreset.entries.forEach { preset ->
                                                val isSel = preset == subtitleSizePreset
                                                Surface(
                                                    onClick = { subtitleSizePreset = preset },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isSel) CifliXAmber else Color.White.copy(alpha = 0.06f),
                                                    border = BorderStroke(1.dp, if (isSel) CifliXAmber else Color.White.copy(alpha = 0.14f)),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 11.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = preset.labelAr,
                                                            color = if (isSel) Color.Black else Color.White,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = "${preset.sizeSp.toInt()}",
                                                            color = if (isSel) Color.Black.copy(alpha = 0.72f) else CifliXTextSecondary,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("مكان ظهور الترجمة", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    if (subtitleVerticalPosition >= 0.20f) "أعلى الشاشة" else if (subtitleVerticalPosition <= 0.08f) "أسفل الشاشة" else "بالوسط",
                                                    color = CifliXAmber,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                            Slider(
                                                value = subtitleVerticalPosition,
                                                onValueChange = {
                                                    subtitleVerticalPosition = it
                                                    subtitlePositionPreferences.edit()
                                                        .putFloat("subtitle_vertical_position", it)
                                                        .apply()
                                                },
                                                valueRange = 0.03f..0.38f,
                                                colors = androidx.compose.material3.SliderDefaults.colors(
                                                    thumbColor = CifliXAmber,
                                                    activeTrackColor = CifliXAmber,
                                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                                )
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("أسفل", color = CifliXTextSecondary, style = MaterialTheme.typography.labelSmall)
                                                Text("أعلى", color = CifliXTextSecondary, style = MaterialTheme.typography.labelSmall)
                                            }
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
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            itemsIndexed(episodesQueue) { _, ep ->
                                                val isCur = ep.id == currentEpisodeId
                                                DrawerEpisodeRow(
                                                    episode = ep,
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
}

@Composable
private fun CinemaSeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    isDragging: Boolean,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    val playedFrac = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val bufferedFrac = (bufferedMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFrac by remember { mutableFloatStateOf(playedFrac) }
    val activeFrac = if (isDragging) dragFrac else playedFrac

    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 3.5.dp,
        label = "seek_track_h"
    )
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 6.dp,
        label = "seek_thumb_r"
    )

    val density = LocalDensity.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeDur) {
                detectTapGestures { offset ->
                    val frac = PlayerUiLogic.computeSeekFractionFromX(offset.x, widthPx)
                    onSeekCommit(PlayerUiLogic.computeSeekPositionMs(frac, safeDur))
                }
            }
            .pointerInput(safeDur) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        val frac = PlayerUiLogic.computeSeekFractionFromX(startOffset.x, widthPx)
                        dragFrac = frac
                        onSeekPreview(PlayerUiLogic.computeSeekPositionMs(frac, safeDur))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = PlayerUiLogic.computeSeekFractionFromX(change.position.x, widthPx)
                        dragFrac = frac
                        onSeekPreview(PlayerUiLogic.computeSeekPositionMs(frac, safeDur))
                    },
                    onDragEnd = {
                        onSeekCommit(PlayerUiLogic.computeSeekPositionMs(dragFrac, safeDur))
                    },
                    onDragCancel = {
                        onSeekCommit(PlayerUiLogic.computeSeekPositionMs(dragFrac, safeDur))
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        if (isDragging) {
            val bubbleOffsetPx = with(density) {
                (activeFrac * widthPx - 36.dp.toPx()).roundToInt()
                    .coerceIn(0, (widthPx - 72.dp.toPx()).roundToInt().coerceAtLeast(0))
            }
            Surface(
                color = Color.Black.copy(alpha = 0.88f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, CifliXAmber.copy(alpha = 0.65f)),
                modifier = Modifier
                    .offset { IntOffset(bubbleOffsetPx, with(density) { (-34).dp.roundToPx() }) }
            ) {
                Text(
                    text = PlayerUiLogic.formatDurationMs(
                        PlayerUiLogic.computeSeekPositionMs(activeFrac, safeDur)
                    ),
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            val trackH = trackHeightDp.toPx()
            val centerY = size.height / 2f
            val topY = centerY - trackH / 2f
            val radius = CornerRadius(trackH / 2f, trackH / 2f)

            // Base track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackH),
                cornerRadius = radius
            )

            // Buffered track
            if (bufferedFrac > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * bufferedFrac, trackH),
                    cornerRadius = radius
                )
            }

            // Active gradient track
            val activeW = (size.width * activeFrac).coerceAtLeast(0f)
            if (activeW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(CifliXAmber, CifliXOrange)),
                    topLeft = Offset(0f, topY),
                    size = Size(activeW, trackH),
                    cornerRadius = radius
                )
            }

            // Thumb glow + inner dot
            val thumbX = activeW.coerceIn(thumbRadiusDp.toPx(), (size.width - thumbRadiusDp.toPx()).coerceAtLeast(thumbRadiusDp.toPx()))
            if (isDragging) {
                drawCircle(
                    color = CifliXAmber.copy(alpha = 0.30f),
                    radius = thumbRadiusDp.toPx() * 1.9f,
                    center = Offset(thumbX, centerY)
                )
            }
            drawCircle(
                color = CifliXAmber,
                radius = thumbRadiusDp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadiusDp.toPx() * 0.42f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
private fun DoubleTapSeekZoneOverlay(
    isForward: Boolean,
    secondsLabel: String
) {
    val brush = if (isForward) {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.16f)))
    } else {
        Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(brush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isForward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                contentDescription = null,
                tint = CifliXAmber,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = if (isForward) "+$secondsLabel" else "-$secondsLabel",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun VerticalMeterPill(
    icon: ImageVector,
    fraction: Float,
    percent: Int,
    label: String
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Surface(
        color = Color.Black.copy(alpha = 0.78f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = CifliXAmber, modifier = Modifier.size(20.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(clamped)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(listOf(CifliXAmber, CifliXOrange))
                        )
                )
            }
            Text(
                text = "$percent%",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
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
        shape = RoundedCornerShape(11.dp),
        color = Color.Black.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = CifliXAmber, modifier = Modifier.size(16.dp))
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (highlighted) CifliXAmber.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) CifliXAmber.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) CifliXAmber else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (highlighted) CifliXAmber else Color.White,
                fontSize = 12.sp,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PanelOptionRow(
    label: String,
    subtitle: String? = null,
    badgeText: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CifliXAmber.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CifliXAmber.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f)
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
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = if (selected) CifliXAmber else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = if (selected) Color.Black else Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
}

@Composable
private fun DrawerEpisodeRow(
    episode: EpisodeItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) CifliXAmber.copy(alpha = 0.14f) else CifliXSurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CifliXAmber.copy(alpha = 0.70f) else CifliXCardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (!episode.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.thumbnailUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = CifliXAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "م${episode.season} · ح${episode.episode}",
                    color = CifliXAmber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = episode.title,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    episode.runtimeMinutes?.let { add("$it دقيقة") }
                    if (selected) add("يُعرض الآن")
                }.joinToString(" • ")
                if (metaParts.isNotBlank()) {
                    Text(
                        text = metaParts,
                        color = if (selected) CifliXAmber else CifliXTextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
