package com.ciflix.app.ui.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.domain.model.SubtitleTrack
import com.ciflix.app.domain.model.WatchHistoryItem
import com.ciflix.app.domain.repository.LibraryRepository
import com.ciflix.app.engine.CloudStreamProtocolEngine
import com.ciflix.app.engine.UnifiedMediaEngine
import com.ciflix.app.metadata.TmdbMetadataClient
import com.ciflix.app.player.ActivePlaybackSession
import com.ciflix.app.player.PlaybackSessionStore
import com.ciflix.app.ui.navigation.CifliXRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class DetailUiState(
    val isLoading: Boolean = true,
    val isEnrichingMetadata: Boolean = false,
    val item: MediaItem? = null,
    val selectedSeason: Int? = null,
    val isFavorite: Boolean = false,
    val isWatchLater: Boolean = false,
    val movieResumeFraction: Float? = null,
    val episodeProgressById: Map<String, Float> = emptyMap(),
    val watchedEpisodeIds: Set<String> = emptySet(),
    val resumeEpisode: EpisodeItem? = null,
    val similarWorks: List<MediaItem> = emptyList(),
    val isResolvingStreams: Boolean = false,
    val showStreamsSheet: Boolean = false,
    val resolvedStreams: List<StreamSource> = emptyList(),
    val resolvedSubtitles: List<SubtitleTrack> = emptyList(),
    val activeEpisode: EpisodeItem? = null,
    val error: String? = null,
    val streamError: String? = null
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val unifiedMediaEngine: UnifiedMediaEngine,
    private val cloudStreamEngine: CloudStreamProtocolEngine,
    private val tmdbMetadataClient: TmdbMetadataClient,
    private val libraryRepository: LibraryRepository,
    private val playbackSessionStore: PlaybackSessionStore
) : ViewModel() {

    private val route = savedStateHandle.toRoute<CifliXRoute.Detail>()
    val compositeKey: String = route.compositeKey
    private var didAutoResolve = false

    private val itemFlow = MutableStateFlow<MediaItem?>(unifiedMediaEngine.getCachedItem(compositeKey))
    private val loadingFlow = MutableStateFlow(true)
    private val enrichingFlow = MutableStateFlow(false)
    private val seasonFlow = MutableStateFlow<Int?>(null)
    private val resolvingFlow = MutableStateFlow(false)
    private val sheetFlow = MutableStateFlow(false)
    private val streamsFlow = MutableStateFlow<List<StreamSource>>(emptyList())
    private val subsFlow = MutableStateFlow<List<SubtitleTrack>>(emptyList())
    private val episodeFlow = MutableStateFlow<EpisodeItem?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val streamErrorFlow = MutableStateFlow<String?>(null)
    private val historyCacheFlow = MutableStateFlow<List<WatchHistoryItem>>(emptyList())

    val uiState: StateFlow<DetailUiState> = combine(
        combine(
            loadingFlow,
            enrichingFlow,
            itemFlow,
            seasonFlow,
            libraryRepository.observeFavorites()
        ) { loading, enriching, item, season, favs ->
            Triple(loading to enriching, item, season to favs.any { it.mediaId == compositeKey })
        },
        combine(
            libraryRepository.observeWatchLater(),
            libraryRepository.observeHistory()
        ) { later, history ->
            historyCacheFlow.value = history
            later.any { it.mediaId == compositeKey } to history.filter { it.mediaId == compositeKey }
        },
        combine(resolvingFlow, sheetFlow, streamsFlow, subsFlow, episodeFlow) { resolving, sheet, streams, subs, ep ->
            Triple(resolving to sheet, streams to subs, ep)
        },
        combine(errorFlow, streamErrorFlow) { err, sErr -> err to sErr }
    ) { mainPart, libPart, streamPart, errs ->
        val (loading, enriching) = mainPart.first
        val item = mainPart.second
        val (selectedSeason, isFav) = mainPart.third
        val (isLater, mediaHistory) = libPart

        val epProgress = mutableMapOf<String, Float>()
        val watchedEps = mutableSetOf<String>()
        var movieProgress: Float? = null

        mediaHistory.forEach { entry ->
            val frac = if (entry.durationMs > 0L) {
                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val epId = entry.episodeId
            if (!epId.isNullOrBlank()) {
                epProgress[epId] = frac
                if (frac >= 0.90f) watchedEps.add(epId)
            } else if (frac > 0.02f && frac < 0.90f) {
                movieProgress = frac
            }
        }

        val allEpisodes = item?.seasons?.flatMap { it.episodes }.orEmpty()
        val latestEpHistory = mediaHistory.firstOrNull { !it.episodeId.isNullOrBlank() }
        val resumeEp = latestEpHistory?.let { hist ->
            allEpisodes.firstOrNull { it.id == hist.episodeId }
        }

        val mergedSimilar = if (item != null) {
            val fromPlugin = item.similarItems
            val fromCatalog = unifiedMediaEngine.findSimilarCachedItems(item, limit = 12)
            (fromPlugin + fromCatalog)
                .distinctBy { unifiedMediaEngine.compositeKey(it) }
                .filter { unifiedMediaEngine.compositeKey(it) != compositeKey }
                .take(15)
        } else {
            emptyList()
        }

        DetailUiState(
            isLoading = loading,
            isEnrichingMetadata = enriching,
            item = item,
            selectedSeason = selectedSeason ?: resumeEp?.season ?: item?.seasons?.firstOrNull()?.season,
            isFavorite = isFav,
            isWatchLater = isLater,
            movieResumeFraction = movieProgress,
            episodeProgressById = epProgress,
            watchedEpisodeIds = watchedEps,
            resumeEpisode = resumeEp,
            similarWorks = mergedSimilar,
            isResolvingStreams = streamPart.first.first,
            showStreamsSheet = streamPart.first.second,
            resolvedStreams = streamPart.second.first,
            resolvedSubtitles = streamPart.second.second,
            activeEpisode = streamPart.third,
            error = errs.first,
            streamError = errs.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DetailUiState()
    )

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            loadingFlow.value = true
            errorFlow.value = null
            runCatching {
                if (unifiedMediaEngine.getCachedItem(compositeKey) != null) {
                    unifiedMediaEngine.loadDetail(compositeKey)
                } else {
                    val parts = compositeKey.split("::", limit = 2)
                    if (parts.size == 2) {
                        cloudStreamEngine.loadDetail(parts[0], parts[1], null)
                    } else {
                        throw IllegalStateException("تعذر استرجاع تفاصيل العمل.")
                    }
                }
            }.onSuccess { detailed ->
                itemFlow.value = detailed
                if (seasonFlow.value == null) {
                    seasonFlow.value = detailed.seasons.firstOrNull()?.season
                }
                loadingFlow.value = false

                // Optional real TMDB enrichment (strictly no-op when API key is not present)
                launch {
                    enrichingFlow.value = true
                    val tmdb = runCatching { tmdbMetadataClient.enrichIfAvailable(detailed) }.getOrNull()
                    if (tmdb != null) {
                        itemFlow.value = TmdbMetadataClient.mergeMetadata(itemFlow.value ?: detailed, tmdb)
                    }
                    enrichingFlow.value = false
                }

                if (route.autoResolve && !didAutoResolve) {
                    didAutoResolve = true
                    val targetEpisode = if (detailed.seasons.isNotEmpty()) {
                        val lastWatched = runCatching {
                            libraryRepository.observeHistory().first()
                                .firstOrNull { it.mediaId == compositeKey && it.episodeId != null }
                        }.getOrNull()
                        val allEps = detailed.seasons.flatMap { it.episodes }
                        allEps.firstOrNull { it.id == lastWatched?.episodeId }
                            ?: detailed.seasons.firstOrNull()?.episodes?.firstOrNull()
                    } else {
                        null
                    }
                    loadStreams(targetEpisode)
                }
            }.onFailure { err ->
                errorFlow.value = err.message ?: "تعذر جلب تفاصيل العمل."
                loadingFlow.value = false
            }
        }
    }

    fun selectSeason(season: Int) {
        seasonFlow.value = season
    }

    fun toggleFavorite() {
        val current = itemFlow.value ?: return
        viewModelScope.launch {
            libraryRepository.toggleFavorite(compositeKey, current.title, current.posterUrl, current.type)
        }
    }

    fun toggleWatchLater() {
        val current = itemFlow.value ?: return
        viewModelScope.launch {
            libraryRepository.toggleWatchLater(compositeKey, current.title, current.posterUrl, current.type)
        }
    }

    fun loadStreams(episode: EpisodeItem? = null) {
        viewModelScope.launch {
            episodeFlow.value = episode
            sheetFlow.value = true
            resolvingFlow.value = true
            streamErrorFlow.value = null
            streamsFlow.value = emptyList()
            subsFlow.value = emptyList()

            runCatching {
                unifiedMediaEngine.resolveStreams(compositeKey, episode)
            }.onSuccess { resolved ->
                streamsFlow.value = resolved.streams
                subsFlow.value = resolved.subtitles
                streamErrorFlow.value = resolved.failureReason
            }.onFailure { err ->
                streamErrorFlow.value = err.message ?: "تعذر استخراج روابط المشاهدة."
            }
            resolvingFlow.value = false
        }
    }

    fun dismissStreamsSheet() {
        sheetFlow.value = false
    }

    fun compositeKeyOf(item: MediaItem): String = unifiedMediaEngine.compositeKey(item)

    fun preparePlaybackSession(selectedIndex: Int): String? {
        val current = itemFlow.value ?: return null
        val sources = streamsFlow.value
        if (selectedIndex !in sources.indices) return null
        val ep = episodeFlow.value
        val displayTitle = if (ep != null) "${current.title} - ${ep.title}" else current.title
        val mediaKey = if (ep != null) "${compositeKey}::${ep.id}" else compositeKey

        val savedEntry = historyCacheFlow.value.firstOrNull { it.mediaKey == mediaKey }
        val resumeMs = if (savedEntry != null && savedEntry.durationMs > 0L) {
            val frac = savedEntry.positionMs.toFloat() / savedEntry.durationMs.toFloat()
            if (frac in 0.02f..0.90f) savedEntry.positionMs else 0L
        } else {
            0L
        }

        val orderedEpisodes = current.seasons
            .flatMap { it.episodes }
            .sortedWith(compareBy({ it.season }, { it.episode }))

        playbackSessionStore.startSession(
            ActivePlaybackSession(
                mediaId = compositeKey,
                mediaKey = mediaKey,
                title = displayTitle,
                baseTitle = current.title,
                posterUrl = current.posterUrl,
                episodeId = ep?.id,
                season = ep?.season,
                episode = ep?.episode,
                episodeTitle = ep?.title,
                sources = sources,
                selectedSourceIndex = selectedIndex,
                externalSubtitles = subsFlow.value,
                resumePositionMs = resumeMs,
                episodesQueue = orderedEpisodes
            )
        )
        sheetFlow.value = false
        return mediaKey
    }
}
