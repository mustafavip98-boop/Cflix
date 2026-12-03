package com.ciflix.app.player

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.ciflix.app.domain.model.EpisodeItem
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
enum class VideoResizeMode(
    val labelAr: String,
    val resizeModeInt: Int
) {
    FIT("ملائم", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("ملء الشاشة", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("تمديد", AspectRatioFrameLayout.RESIZE_MODE_FILL);

    fun next(): VideoResizeMode = when (this) {
        FIT -> ZOOM
        ZOOM -> FILL
        FILL -> FIT
    }
}

enum class SubtitleSizePreset(
    val labelAr: String,
    val sizeSp: Float
) {
    SMALL("صغير", 16f),
    MEDIUM("متوسط", 20f),
    LARGE("كبير", 24f),
    XLARGE("ضخم", 28f)
}

enum class PlayerGestureKind {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK
}

data class AdjacentEpisodes(
    val previous: EpisodeItem?,
    val next: EpisodeItem?
)

object PlayerUiLogic {
    val PLAYBACK_SPEEDS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun formatRemainingMs(positionMs: Long, durationMs: Long): String {
        if (durationMs <= 1L) return "-00:00"
        val rem = (durationMs - positionMs).coerceAtLeast(0L)
        return "-${formatDurationMs(rem)}"
    }

    fun formatSpeedLabel(speed: Float): String {
        return if ((speed * 100f).roundToInt() % 100 == 0) {
            "${speed.toInt()}.0x"
        } else {
            val formatted = ((speed * 100f).roundToInt() / 100f).toString().trimEnd('0').trimEnd('.')
            "${formatted}x"
        }
    }

    fun computeAdjustedBrightness(
        startBrightness: Float,
        dragDeltaY: Float,
        containerHeightPx: Float
    ): Float {
        if (containerHeightPx <= 1f) return startBrightness.coerceIn(0.05f, 1.0f)
        val sensitivity = 1.15f
        val deltaFraction = (-dragDeltaY / containerHeightPx) * sensitivity
        return (startBrightness + deltaFraction).coerceIn(0.05f, 1.0f)
    }

    fun computeAdjustedVolume(
        startVolumeFraction: Float,
        dragDeltaY: Float,
        containerHeightPx: Float
    ): Float {
        if (containerHeightPx <= 1f) return startVolumeFraction.coerceIn(0f, 1f)
        val sensitivity = 1.25f
        val deltaFraction = (-dragDeltaY / containerHeightPx) * sensitivity
        return (startVolumeFraction + deltaFraction).coerceIn(0f, 1f)
    }

    fun computeScrubTargetMs(
        startPositionMs: Long,
        durationMs: Long,
        dragDeltaX: Float,
        containerWidthPx: Float
    ): Long {
        if (durationMs <= 1L || containerWidthPx <= 1f) return startPositionMs.coerceAtLeast(0L)
        // Standard physical LTR screen direction: dragging right seeks forward, dragging left seeks backward
        val maxWindowMs = minOf(durationMs, 180_000L).coerceAtLeast(30_000L)
        val offsetMs = ((dragDeltaX / containerWidthPx) * maxWindowMs).toLong()
        return (startPositionMs + offsetMs).coerceIn(0L, durationMs)
    }

    fun computeSeekFractionFromX(touchX: Float, widthPx: Float): Float {
        if (widthPx <= 1f) return 0f
        return (touchX / widthPx).coerceIn(0f, 1f)
    }

    fun computeSeekPositionMs(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 1L) return 0L
        return (fraction.coerceIn(0f, 1f) * durationMs.toFloat()).toLong().coerceIn(0L, durationMs)
    }

    fun skipClamped(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        if (durationMs <= 1L) return 0L
        return (currentMs + deltaMs).coerceIn(0L, durationMs)
    }

    fun formatSeekDeltaBadge(deltaMs: Long): String {
        val sec = (deltaMs / 1000L)
        val sign = if (sec >= 0) "+" else "-"
        return "$sign${abs(sec)}ث"
    }

    fun findAdjacentEpisodes(
        episodesQueue: List<EpisodeItem>,
        currentEpisodeId: String?
    ): AdjacentEpisodes {
        if (episodesQueue.isEmpty() || currentEpisodeId.isNullOrBlank()) {
            return AdjacentEpisodes(previous = null, next = null)
        }
        val ordered = episodesQueue.sortedWith(compareBy({ it.season }, { it.episode }))
        val idx = ordered.indexOfFirst { it.id == currentEpisodeId }
        if (idx < 0) return AdjacentEpisodes(previous = null, next = null)
        return AdjacentEpisodes(
            previous = ordered.getOrNull(idx - 1),
            next = ordered.getOrNull(idx + 1)
        )
    }

    @OptIn(UnstableApi::class)
    fun formatVideoQualityBadge(format: Format?): String? {
        if (format == null || format.height <= 0) return null
        val res = "${format.height}p"
        val fps = if (format.frameRate > 25f) " · ${format.frameRate.roundToInt()}fps" else ""
        return "$res$fps"
    }
}
