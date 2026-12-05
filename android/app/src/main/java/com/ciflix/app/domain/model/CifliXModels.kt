package com.ciflix.app.domain.model

import androidx.compose.runtime.Immutable

enum class ProtocolKind {
    NUVIO_ADDON,
    NUVIO_REPOSITORY,
    CLOUDSTREAM_REPOSITORY,
    JSON_SOURCE
}

enum class PluginConnectionStatus {
    CONNECTED,
    METADATA_ONLY,
    PARTIAL,
    REPO_INDEX,
    ERROR
}

enum class MediaType {
    MOVIE,
    SERIES,
    ANIME
}

enum class StreamContainer {
    HLS,
    DASH,
    MP4,
    HTML_REJECTED,
    UNKNOWN
}

enum class BandwidthMode {
    AUTO,
    LOW_360P,
    MEDIUM_480P,
    HIGH_720P
}

data class CatalogDescriptor(
    val id: String,
    val type: MediaType?,
    val name: String,
    val endpoint: String? = null,
    val supportsSearch: Boolean = false,
    val supportsPagination: Boolean = true
)

data class PluginEndpoints(
    val catalog: String? = null,
    val movies: String? = null,
    val series: String? = null,
    val search: String? = null,
    val meta: String? = null,
    val stream: String? = null,
    val subtitles: String? = null
)

data class PluginSource(
    val id: String,
    val manifestId: String,
    val name: String,
    val description: String,
    val version: String,
    val logoUrl: String? = null,
    val sourceUrl: String,
    val baseUrl: String,
    val protocol: ProtocolKind,
    val enabled: Boolean,
    val supportsCatalog: Boolean,
    val supportsSearch: Boolean,
    val supportsMeta: Boolean,
    val supportsStream: Boolean,
    val isMetadataOnly: Boolean,
    val connectionStatus: PluginConnectionStatus,
    val runtimeConstraint: String? = null,
    val lastError: String? = null,
    val lastCheckedAtEpochMs: Long = 0L
)

data class SubtitleTrack(
    val id: String,
    val url: String,
    val lang: String,
    val label: String,
    val headers: Map<String, String> = emptyMap()
)

data class StreamSource(
    val id: String,
    val pluginId: String,
    val pluginName: String,
    val protocol: ProtocolKind,
    val url: String,
    val title: String,
    val quality: String? = null,
    val container: StreamContainer,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val verified: Boolean = false,
    val verificationStatus: Int? = null,
    val contentType: String? = null,
    val error: String? = null,
    val isAdaptiveBitrate: Boolean = container == StreamContainer.HLS || container == StreamContainer.DASH
)

@Immutable
data class CastMember(
    val name: String,
    val role: String? = null,
    val profileImageUrl: String? = null
)

@Immutable
data class EpisodeItem(
    val id: String,
    val season: Int,
    val episode: Int,
    val title: String,
    val overview: String? = null,
    val thumbnailUrl: String? = null,
    val released: String? = null,
    val runtimeMinutes: Int? = null,
    val data: String = id
)

@Immutable
data class SeasonGroup(
    val season: Int,
    val name: String,
    val episodes: List<EpisodeItem>
)

@Immutable
data class MediaItem(
    val id: String,
    val sourceId: String,
    val pluginId: String,
    val pluginName: String,
    val protocol: ProtocolKind,
    val type: MediaType,
    val title: String,
    val originalTitle: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val description: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val ratingSource: String? = null,
    val ratingVoteCount: Int? = null,
    val runtimeMinutes: Int? = null,
    val ageRating: String? = null,
    val country: String? = null,
    val language: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val directors: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    val similarItems: List<MediaItem> = emptyList(),
    val imdbId: String? = null,
    val tmdbId: String? = null,
    val seasons: List<SeasonGroup> = emptyList(),
    val sourceData: String = id,
    val apiName: String? = null,
    val qualityTags: List<String> = emptyList()
)

@Immutable
data class HomeSectionPagerDescriptor(
    val pageData: String = "",
    val pageName: String = "",
    val horizontalImages: Boolean = false,
    val catalogType: String? = null,
    val catalogId: String? = null,
    val apiName: String? = null,
    val hasNext: Boolean = false
)

@Immutable
data class HomeCatalogSection(
    val id: String,
    val title: String,
    val pluginId: String,
    val pluginName: String,
    val protocol: ProtocolKind,
    val items: List<MediaItem>,
    val totalCount: Int? = null,
    val pager: HomeSectionPagerDescriptor? = null
)

data class WatchHistoryItem(
    val mediaKey: String,
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val episodeId: String?,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtEpochMs: Long
)

data class LibraryBookmarkItem(
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val type: MediaType,
    val isFavorite: Boolean,
    val isWatchLater: Boolean
)

data class UserPreferences(
    val bandwidthMode: BandwidthMode = BandwidthMode.AUTO,
    val preferredSubtitleLang: String = "ar",
    val autoPlayNextEpisode: Boolean = true,
    val skipIntroAutomatically: Boolean = false,
    val skipRecapAutomatically: Boolean = false,
    val themeAccent: String = "gold",
    val posterSize: String = "medium",
    val downloadQuality: String = "720p",
    val episodeNotifications: Boolean = true,
    val subtitleFontSizeSp: Int = 20,
    val subtitleFontFamily: String = "default",
    val subtitleTextColor: String = "white",
    val subtitleBackgroundAlpha: Float = 0f,
    val subtitleBottomPadding: Float = 0.12f,
    val librarySyncEnabled: Boolean = false
)
