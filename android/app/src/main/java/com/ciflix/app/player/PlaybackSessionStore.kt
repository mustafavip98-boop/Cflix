package com.ciflix.app.player

import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.domain.model.SubtitleTrack
import javax.inject.Inject
import javax.inject.Singleton

data class ActivePlaybackSession(
    val mediaId: String,
    val mediaKey: String,
    val title: String,
    val posterUrl: String?,
    val episodeId: String?,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val sources: List<StreamSource>,
    val selectedSourceIndex: Int = 0,
    val externalSubtitles: List<SubtitleTrack> = emptyList(),
    val resumePositionMs: Long = 0L
)

@Singleton
class PlaybackSessionStore @Inject constructor() {
    @Volatile
    var currentSession: ActivePlaybackSession? = null
        private set

    fun startSession(session: ActivePlaybackSession) {
        currentSession = session
    }

    fun selectSource(index: Int) {
        val cur = currentSession ?: return
        if (index in cur.sources.indices) {
            currentSession = cur.copy(selectedSourceIndex = index)
        }
    }

    fun clear() {
        currentSession = null
    }
}
