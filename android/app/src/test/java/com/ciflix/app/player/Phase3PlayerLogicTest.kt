package com.ciflix.app.player

import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3PlayerLogicTest {

    @Test
    fun `VideoResizeMode cycles FIT to ZOOM to FILL to FIT cleanly`() {
        assertEquals(VideoResizeMode.ZOOM, VideoResizeMode.FIT.next())
        assertEquals(VideoResizeMode.FILL, VideoResizeMode.ZOOM.next())
        assertEquals(VideoResizeMode.FIT, VideoResizeMode.FILL.next())
    }

    @Test
    fun `gesture brightness and volume adjustments clamp strictly within safe bounds`() {
        val brightUp = PlayerUiLogic.computeAdjustedBrightness(0.8f, -500f, 1000f)
        assertEquals(1.0f, brightUp, 0.001f)

        val brightDown = PlayerUiLogic.computeAdjustedBrightness(0.2f, 800f, 1000f)
        assertEquals(0.05f, brightDown, 0.001f)

        val volMax = PlayerUiLogic.computeAdjustedVolume(0.7f, -600f, 1000f)
        assertEquals(1.0f, volMax, 0.001f)

        val volMin = PlayerUiLogic.computeAdjustedVolume(0.3f, 600f, 1000f)
        assertEquals(0.0f, volMin, 0.001f)
    }

    @Test
    fun `horizontal scrub seek computes clamped target position and readable delta badge`() {
        val forward = PlayerUiLogic.computeScrubTargetMs(
            startPositionMs = 60_000L,
            durationMs = 300_000L,
            dragDeltaX = 250f,
            containerWidthPx = 1000f
        )
        assertTrue(forward > 60_000L)
        assertEquals("+45ث", PlayerUiLogic.formatSeekDeltaBadge(45_000L))
        assertEquals("-15ث", PlayerUiLogic.formatSeekDeltaBadge(-15_000L))

        val clampedStart = PlayerUiLogic.computeScrubTargetMs(
            startPositionMs = 5_000L,
            durationMs = 300_000L,
            dragDeltaX = -900f,
            containerWidthPx = 1000f
        )
        assertEquals(0L, clampedStart)
    }

    @Test
    fun `duration, remaining time, and playback speed format cleanly`() {
        assertEquals("01:05", PlayerUiLogic.formatDurationMs(65_000L))
        assertEquals("1:01:05", PlayerUiLogic.formatDurationMs(3_665_000L))
        assertEquals("-01:00", PlayerUiLogic.formatRemainingMs(40_000L, 100_000L))
        assertEquals("1.0x", PlayerUiLogic.formatSpeedLabel(1.0f))
        assertEquals("1.25x", PlayerUiLogic.formatSpeedLabel(1.25f))
        assertEquals("2.0x", PlayerUiLogic.formatSpeedLabel(2.0f))
    }

    @Test
    fun `findAdjacentEpisodes orders across seasons and resolves previous and next correctly`() {
        val episodes = listOf(
            EpisodeItem(id = "s2e1", season = 2, episode = 1, title = "S2E1"),
            EpisodeItem(id = "s1e2", season = 1, episode = 2, title = "S1E2"),
            EpisodeItem(id = "s1e1", season = 1, episode = 1, title = "S1E1")
        )

        val first = PlayerUiLogic.findAdjacentEpisodes(episodes, "s1e1")
        assertNull(first.previous)
        assertEquals("s1e2", first.next?.id)

        val middle = PlayerUiLogic.findAdjacentEpisodes(episodes, "s1e2")
        assertEquals("s1e1", middle.previous?.id)
        assertEquals("s2e1", middle.next?.id)

        val last = PlayerUiLogic.findAdjacentEpisodes(episodes, "s2e1")
        assertEquals("s1e2", last.previous?.id)
        assertNull(last.next)
    }

    @Test
    fun `PlaybackSessionStore preserves source selection and episode transition updates`() {
        val store = PlaybackSessionStore()
        val s1 = StreamSource(
            id = "src1",
            pluginId = "cinemana",
            pluginName = "Cinemana",
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            url = "https://cdn.example/video.m3u8",
            title = "Main 1080p",
            quality = "1080p",
            container = StreamContainer.HLS,
            headers = mapOf("Referer" to "https://cinemana.shabakaty.com/")
        )
        val ep1 = EpisodeItem(id = "ep1", season = 1, episode = 1, title = "Pilot")
        val ep2 = EpisodeItem(id = "ep2", season = 1, episode = 2, title = "Next")

        store.startSession(
            ActivePlaybackSession(
                mediaId = "cinemana::show-1",
                mediaKey = "cinemana::show-1::ep1",
                title = "Show - Pilot",
                baseTitle = "Show",
                posterUrl = null,
                episodeId = "ep1",
                season = 1,
                episode = 1,
                episodeTitle = "Pilot",
                sources = listOf(s1),
                episodesQueue = listOf(ep1, ep2)
            )
        )

        store.updateSession { cur ->
            cur.copy(
                mediaKey = "cinemana::show-1::ep2",
                title = "${cur.baseTitle} - Next",
                episodeId = ep2.id,
                episode = ep2.episode,
                episodeTitle = ep2.title
            )
        }

        val updated = store.currentSession!!
        assertEquals("Show - Next", updated.title)
        assertEquals("ep2", updated.episodeId)
        assertEquals("https://cinemana.shabakaty.com/", updated.sources.first().headers["Referer"])
    }

    @Test
    fun `seekbar fraction and clamped skip helpers behave accurately`() {
        assertEquals(0.0f, PlayerUiLogic.computeSeekFractionFromX(-25f, 1000f), 0.001f)
        assertEquals(0.5f, PlayerUiLogic.computeSeekFractionFromX(500f, 1000f), 0.001f)
        assertEquals(1.0f, PlayerUiLogic.computeSeekFractionFromX(1200f, 1000f), 0.001f)

        assertEquals(60_000L, PlayerUiLogic.computeSeekPositionMs(0.5f, 120_000L))
        assertEquals(95_000L, PlayerUiLogic.skipClamped(10_000L, 85_000L, 120_000L))
        assertEquals(0L, PlayerUiLogic.skipClamped(5_000L, -10_000L, 120_000L))
        assertEquals(120_000L, PlayerUiLogic.skipClamped(115_000L, 10_000L, 120_000L))
        assertEquals(20f, SubtitleSizePreset.MEDIUM.sizeSp, 0.001f)
    }
}
