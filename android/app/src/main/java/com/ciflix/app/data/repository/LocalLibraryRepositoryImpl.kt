package com.ciflix.app.data.repository

import com.ciflix.app.data.local.BookmarkEntity
import com.ciflix.app.data.local.CifliXDao
import com.ciflix.app.data.local.WatchHistoryEntity
import com.ciflix.app.domain.model.LibraryBookmarkItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.WatchHistoryItem
import com.ciflix.app.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalLibraryRepositoryImpl @Inject constructor(
    private val dao: CifliXDao
) : LibraryRepository {

    override fun observeHistory(): Flow<List<WatchHistoryItem>> =
        dao.observeHistory().map { rows ->
            rows.map {
                WatchHistoryItem(
                    mediaKey = it.mediaKey,
                    mediaId = it.mediaId,
                    title = it.title,
                    posterUrl = it.posterUrl,
                    episodeId = it.episodeId,
                    season = it.season,
                    episode = it.episode,
                    episodeTitle = it.episodeTitle,
                    positionMs = it.positionMs,
                    durationMs = it.durationMs,
                    updatedAtEpochMs = it.updatedAtEpochMs
                )
            }
        }

    override fun observeFavorites(): Flow<List<LibraryBookmarkItem>> =
        dao.observeFavorites().map { rows -> rows.map { it.toDomain() } }

    override fun observeWatchLater(): Flow<List<LibraryBookmarkItem>> =
        dao.observeWatchLater().map { rows -> rows.map { it.toDomain() } }

    override suspend fun upsertWatchProgress(entry: WatchHistoryItem) {
        dao.upsertHistory(
            WatchHistoryEntity(
                mediaKey = entry.mediaKey,
                mediaId = entry.mediaId,
                title = entry.title,
                posterUrl = entry.posterUrl,
                episodeId = entry.episodeId,
                season = entry.season,
                episode = entry.episode,
                episodeTitle = entry.episodeTitle,
                positionMs = entry.positionMs,
                durationMs = entry.durationMs,
                updatedAtEpochMs = entry.updatedAtEpochMs
            )
        )
    }

    override suspend fun removeHistoryEntry(mediaKey: String) {
        dao.deleteHistory(mediaKey)
    }

    override suspend fun toggleFavorite(
        mediaId: String,
        title: String,
        posterUrl: String?,
        type: MediaType
    ) {
        val current = dao.getBookmark(mediaId)
        val nextFav = !(current?.isFavorite ?: false)
        val nextLater = current?.isWatchLater ?: false
        if (!nextFav && !nextLater) {
            dao.deleteBookmark(mediaId)
        } else {
            dao.upsertBookmark(
                BookmarkEntity(
                    mediaId = mediaId,
                    title = title,
                    posterUrl = posterUrl,
                    type = type.name,
                    isFavorite = nextFav,
                    isWatchLater = nextLater
                )
            )
        }
    }

    override suspend fun toggleWatchLater(
        mediaId: String,
        title: String,
        posterUrl: String?,
        type: MediaType
    ) {
        val current = dao.getBookmark(mediaId)
        val nextFav = current?.isFavorite ?: false
        val nextLater = !(current?.isWatchLater ?: false)
        if (!nextFav && !nextLater) {
            dao.deleteBookmark(mediaId)
        } else {
            dao.upsertBookmark(
                BookmarkEntity(
                    mediaId = mediaId,
                    title = title,
                    posterUrl = posterUrl,
                    type = type.name,
                    isFavorite = nextFav,
                    isWatchLater = nextLater
                )
            )
        }
    }

    private fun BookmarkEntity.toDomain(): LibraryBookmarkItem = LibraryBookmarkItem(
        mediaId = mediaId,
        title = title,
        posterUrl = posterUrl,
        type = MediaType.entries.firstOrNull { it.name == type } ?: MediaType.MOVIE,
        isFavorite = isFavorite,
        isWatchLater = isWatchLater
    )
}
