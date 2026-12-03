package com.ciflix.app.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.domain.model.SubtitleTrack
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class BandwidthProfile(val maxVideoHeight: Int?, val minBufferMs: Int, val maxBufferMs: Int) {
    AUTO(null, 5_000, 30_000),
    LOW_360P(360, 2_500, 15_000),
    MEDIUM_480P(480, 4_000, 25_000),
    HIGH_720P(720, 6_000, 45_000)
}

data class SelectableTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean,
    val trackType: Int
)

@Singleton
@OptIn(UnstableApi::class)
class Media3PlayerEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var dataSourceFactory: OkHttpDataSource.Factory? = null
    private val activeHeaders = ConcurrentHashMap<String, String>()
    private var lastPlayedSource: StreamSource? = null
    private var lastSubtitles: List<SubtitleTrack> = emptyList()
    private var lastPositionMs: Long = 0L

    fun createOrGetPlayer(
        profile: BandwidthProfile = BandwidthProfile.AUTO,
        preferredSubtitleLang: String = "ar",
        customHeaders: Map<String, String> = emptyMap(),
        onTracksChanged: (Tracks) -> Unit = {},
        onBufferingChanged: (Boolean) -> Unit = {},
        onIsPlayingChanged: (Boolean) -> Unit = {},
        onVideoFormatChanged: (Format?) -> Unit = {},
        onPlaybackEnded: () -> Unit = {},
        onError: (String) -> Unit
    ): ExoPlayer {
        release()

        val selector = DefaultTrackSelector(context).apply {
            applyBandwidthProfile(this, profile)
            if (preferredSubtitleLang.isNotBlank()) {
                parameters = buildUponParameters()
                    .setPreferredTextLanguage(preferredSubtitleLang)
                    .build()
            }
        }
        trackSelector = selector

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                1_500,
                2_500
            )
            .build()

        activeHeaders.clear()
        activeHeaders.putAll(customHeaders)
        val factory = OkHttpDataSource.Factory(okHttpClient)
            .setDefaultRequestProperties(activeHeaders.toMap())
        dataSourceFactory = factory

        val exoPlayer = ExoPlayer.Builder(context)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                onTracksChanged(tracks)
                onVideoFormatChanged(exoPlayer.videoFormat)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                onBufferingChanged(playbackState == Player.STATE_BUFFERING)
                if (playbackState == Player.STATE_READY) {
                    onVideoFormatChanged(exoPlayer.videoFormat)
                } else if (playbackState == Player.STATE_ENDED) {
                    onPlaybackEnded()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onIsPlayingChanged(isPlaying)
            }

            override fun onPlayerError(error: PlaybackException) {
                lastPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                onError("تعذر تشغيل الفيديو (${error.errorCodeName})")
            }
        })

        player = exoPlayer
        return exoPlayer
    }

    fun playSource(
        source: StreamSource,
        externalSubtitles: List<SubtitleTrack> = emptyList(),
        resumePositionMs: Long = 0L
    ) {
        val exo = player ?: return
        lastPlayedSource = source
        lastSubtitles = (source.subtitles + externalSubtitles).distinctBy { it.url }
        lastPositionMs = resumePositionMs

        activeHeaders.clear()
        activeHeaders.putAll(source.headers)
        dataSourceFactory?.setDefaultRequestProperties(activeHeaders.toMap())

        val mimeType = when (source.container) {
            StreamContainer.HLS -> MimeTypes.APPLICATION_M3U8
            StreamContainer.DASH -> MimeTypes.APPLICATION_MPD
            StreamContainer.MP4 -> MimeTypes.VIDEO_MP4
            else -> null
        }

        val subtitleConfigs = lastSubtitles.map { sub ->
            val subMime = when {
                sub.url.contains(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
                sub.url.contains(".ass", ignoreCase = true) || sub.url.contains(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(subMime)
                .setLanguage(sub.lang)
                .setLabel(sub.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }

        val itemBuilder = MediaItem.Builder()
            .setUri(source.url)
            .setSubtitleConfigurations(subtitleConfigs)
        if (mimeType != null) {
            itemBuilder.setMimeType(mimeType)
        }

        exo.setMediaItem(itemBuilder.build())
        exo.prepare()
        if (resumePositionMs > 0L) {
            exo.seekTo(resumePositionMs)
        }
        exo.playWhenReady = true
    }

    fun retryLastPlayback(fromPositionMs: Long = lastPositionMs) {
        val source = lastPlayedSource ?: return
        val exo = player ?: return
        val targetPos = exo.currentPosition.takeIf { it > 0L } ?: fromPositionMs
        playSource(source, lastSubtitles, targetPos)
    }

    fun applyBandwidthProfile(selector: DefaultTrackSelector, profile: BandwidthProfile) {
        val builder = selector.buildUponParameters()
        if (profile.maxVideoHeight != null) {
            builder.setMaxVideoSize(Int.MAX_VALUE, profile.maxVideoHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        selector.parameters = builder.build()
    }

    fun setBandwidthProfile(profile: BandwidthProfile) {
        val selector = trackSelector ?: return
        applyBandwidthProfile(selector, profile)
    }

    fun setPreferredSubtitleLanguage(lang: String) {
        val selector = trackSelector ?: return
        val builder = selector.buildUponParameters()
        if (lang.isNotBlank()) {
            builder.setPreferredTextLanguage(lang)
        } else {
            builder.setPreferredTextLanguage(null)
        }
        selector.parameters = builder.build()
    }

    fun setPlaybackSpeed(speed: Float) {
        player?.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 3.0f))
    }

    fun setSubtitleEnabled(enabled: Boolean) {
        val selector = trackSelector ?: return
        selector.parameters = selector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
    }

    fun extractTrackOptions(tracks: Tracks, trackType: Int): List<SelectableTrackOption> {
        val options = mutableListOf<SelectableTrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == trackType) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val label = when (trackType) {
                        C.TRACK_TYPE_VIDEO -> {
                            val h = format.height
                            val kbps = if (format.bitrate > 0) " (${format.bitrate / 1000} kbps)" else ""
                            if (h > 0) "${h}p$kbps" else "تلقائي"
                        }
                        C.TRACK_TYPE_AUDIO -> {
                            listOfNotNull(format.language, format.label).joinToString(" • ").ifBlank { "مسار صوتي ${i + 1}" }
                        }
                        C.TRACK_TYPE_TEXT -> {
                            listOfNotNull(format.label, format.language).joinToString(" • ").ifBlank { "ترجمة ${i + 1}" }
                        }
                        else -> "مسار ${i + 1}"
                    }
                    options.add(
                        SelectableTrackOption(
                            groupIndex = groupIdx,
                            trackIndex = i,
                            label = label,
                            selected = group.isTrackSelected(i),
                            trackType = trackType
                        )
                    )
                }
            }
        }
        return options
    }

    fun selectTrack(tracks: Tracks, option: SelectableTrackOption) {
        val selector = trackSelector ?: return
        val group = tracks.groups.getOrNull(option.groupIndex) ?: return
        selector.parameters = selector.buildUponParameters()
            .setTrackTypeDisabled(option.trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun clearVideoQualityOverride() {
        val selector = trackSelector ?: return
        selector.parameters = selector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
    }

    fun release() {
        player?.release()
        player = null
        trackSelector = null
        dataSourceFactory = null
    }
}
