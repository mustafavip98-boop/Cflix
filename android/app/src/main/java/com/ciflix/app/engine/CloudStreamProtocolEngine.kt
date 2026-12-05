package com.ciflix.app.engine

import com.ciflix.app.cloudstream.Cs3PluginLoader
import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.HomeSectionPagerDescriptor
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.SeasonGroup
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.ciflix.app.domain.util.MediaDomainUtils
import com.ciflix.app.domain.util.SectionTitleSanitizer
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.utils.ExtractorLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

data class SectionPageResult(
    val items: List<MediaItem>,
    val hasNext: Boolean
)

data class CloudStreamExtractionBatch(
    val links: List<ExtractorLink>,
    val subtitles: List<SubtitleFile>,
    val callbackReportedSuccess: Boolean
)

@Singleton
class CloudStreamProtocolEngine @Inject constructor(
    private val repository: CloudStreamRepository,
    private val pluginLoader: Cs3PluginLoader
) {
    fun loadedProviderSignature(): String =
        pluginLoader.getAllLoadedProviders()
            .map { (key, api) -> "$key:${api.name}" }
            .sorted()
            .joinToString("|")

    suspend fun fetchHomeSections(): List<HomeCatalogSection> = withContext(Dispatchers.IO) {
        repository.ensureEnabledPluginsLoaded()
        val providers = pluginLoader.getAllLoadedProviders()
        if (providers.isEmpty()) return@withContext emptyList()

        supervisorScope {
            providers.map { (pluginKey, api) ->
                async {
                    runCatching {
                        withTimeout(15_000L) {
                            loadProviderHome(pluginKey, api)
                        }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
    }

    private suspend fun loadProviderHome(pluginKey: String, api: MainAPI): List<HomeCatalogSection> {
        if (!api.hasMainPage) return emptyList()
        val pages = api.mainPage.filter { it.data.isNotBlank() || it.name.isNotBlank() }.take(8)
        if (pages.isEmpty()) return emptyList()

        val sections = mutableListOf<HomeCatalogSection>()
        for (page in pages) {
            runCatching {
                val resp = api.getMainPage(1, MainPageRequest(page.name, page.data, page.horizontalImages))
                val respHasNext = resp?.hasNext == true
                resp?.items?.forEach { hpList ->
                    val mapped = hpList.list.map { it.toMediaItem(pluginKey, api) }
                    if (mapped.isNotEmpty()) {
                        sections.add(
                            HomeCatalogSection(
                                id = "${pluginKey}_${api.name}_${hpList.name.hashCode()}",
                                title = SectionTitleSanitizer.cleanSectionTitle(
                                    rawTitle = hpList.name,
                                    pluginName = api.name,
                                    extraAliases = listOf(pluginKey)
                                ),
                                pluginId = pluginKey,
                                pluginName = api.name,
                                protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
                                items = mapped,
                                totalCount = mapped.size,
                                pager = HomeSectionPagerDescriptor(
                                    pageData = page.data,
                                    pageName = page.name,
                                    horizontalImages = page.horizontalImages,
                                    apiName = api.name,
                                    hasNext = respHasNext
                                )
                            )
                        )
                    }
                }
            }
        }
        return sections
    }

    suspend fun loadSectionPage(
        pluginKey: String,
        pager: HomeSectionPagerDescriptor,
        page: Int
    ): SectionPageResult = withContext(Dispatchers.IO) {
        repository.ensureEnabledPluginsLoaded()
        val api = resolveProvider(pluginKey, pager.apiName)
            ?: return@withContext SectionPageResult(emptyList(), hasNext = false)
        if (!api.hasMainPage) return@withContext SectionPageResult(emptyList(), hasNext = false)

        val resp = withTimeout(api.getMainPageTimeoutMs ?: 15_000L) {
            api.getMainPage(
                page,
                MainPageRequest(pager.pageName, pager.pageData, pager.horizontalImages)
            )
        } ?: return@withContext SectionPageResult(emptyList(), hasNext = false)

        val mapped = resp.items.flatMap { hpList ->
            hpList.list.map { it.toMediaItem(pluginKey, api) }
        }
        SectionPageResult(
            items = mapped,
            hasNext = resp.hasNext && mapped.isNotEmpty()
        )
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        repository.ensureEnabledPluginsLoaded()
        val providers = pluginLoader.getAllLoadedProviders()
        if (providers.isEmpty()) return@withContext emptyList()

        supervisorScope {
            providers.map { (pluginKey, api) ->
                async {
                    runCatching {
                        withTimeout(api.searchTimeoutMs ?: 15_000L) {
                            val hits = api.search(trimmed).orEmpty()
                            hits.map { it.toMediaItem(pluginKey, api) }
                        }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
    }

    suspend fun loadDetail(pluginKey: String, urlOrId: String, apiName: String?): MediaItem =
        withContext(Dispatchers.IO) {
            repository.ensureEnabledPluginsLoaded()
            val api = resolveProvider(pluginKey, apiName)
                ?: throw IllegalStateException("الإضافة المطلوبة غير نشطة حالياً.")

            val loaded = withTimeout(api.loadTimeoutMs ?: 20_000L) {
                api.load(urlOrId)
            } ?: throw IllegalStateException("لم يُعِد المصدر تفاصيل صالحة لهذا العمل.")

            loaded.toMediaItem(pluginKey, api)
        }

    suspend fun extractStreams(
        pluginKey: String,
        data: String,
        apiName: String?
    ): CloudStreamExtractionBatch = withContext(Dispatchers.IO) {
        repository.ensureEnabledPluginsLoaded()
        val api = resolveProvider(pluginKey, apiName)
            ?: throw IllegalStateException("مزوّد CloudStream المطلوب غير محمّل.")

        val links = Collections.synchronizedList(mutableListOf<ExtractorLink>())
        val subtitles = Collections.synchronizedList(mutableListOf<SubtitleFile>())

        val successFlag = withTimeout(api.loadLinksTimeoutMs ?: 25_000L) {
            api.loadLinks(
                data = data,
                isCasting = false,
                subtitleCallback = { sub -> subtitles.add(sub) },
                callback = { link -> links.add(link) }
            )
        }

        CloudStreamExtractionBatch(
            links = links.toList(),
            subtitles = subtitles.toList(),
            callbackReportedSuccess = successFlag
        )
    }

    private fun resolveProvider(pluginKey: String, apiName: String?): MainAPI? {
        val loaded = pluginLoader.getLoadedRuntime(pluginKey)
        if (loaded != null) {
            return loaded.providers.firstOrNull { apiName == null || it.name == apiName }
                ?: loaded.providers.firstOrNull()
        }
        return pluginLoader.getAllLoadedProviders()
            .firstOrNull { (key, api) -> key == pluginKey || (apiName != null && api.name == apiName) }
            ?.second
            ?: com.lagradost.cloudstream3.APIHolder.getApiFromNameNull(apiName)
    }

    private fun SearchResponse.toMediaItem(pluginKey: String, api: MainAPI): MediaItem {
        val resolvedType = mapTvType(type)
        val safePoster = posterUrl?.let { api.fixUrlNull(it) }?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }
        val resolvedUrl = api.fixUrl(url)
        val realQualityTags = MediaDomainUtils.extractRealQualityTags(quality?.name, name)
        return MediaItem(
            id = resolvedUrl,
            sourceId = resolvedUrl,
            pluginId = pluginKey,
            pluginName = api.name,
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            type = resolvedType,
            title = name,
            posterUrl = safePoster,
            rating = score?.toDouble(10),
            sourceData = resolvedUrl,
            apiName = api.name,
            qualityTags = realQualityTags
        )
    }

    private fun LoadResponse.toMediaItem(pluginKey: String, api: MainAPI): MediaItem {
        val resolvedType = mapTvType(type)
        val safePoster = posterUrl?.let { api.fixUrlNull(it) }?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }
        val safeBackdrop = backgroundPosterUrl?.let { api.fixUrlNull(it) }?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }

        val (sourceData, seasons) = when (this) {
            is MovieLoadResponse -> dataUrl to emptyList()
            is TvSeriesLoadResponse -> {
                val seasonNamesMap = seasonNames.orEmpty().associate { it.season to it.name }
                val grouped = episodes.groupBy { it.season ?: 1 }.toSortedMap().map { (s, eps) ->
                    SeasonGroup(
                        season = s,
                        name = seasonNamesMap[s]?.takeIf { it.isNotBlank() } ?: "الموسم $s",
                        episodes = eps.mapIndexed { idx, ep -> ep.toEpisodeItem(s, idx + 1, api) }
                    )
                }
                url to grouped
            }
            is AnimeLoadResponse -> {
                val groups = episodes.entries.mapIndexed { idx, (status, eps) ->
                    val seasonNum = idx + 1
                    val label = when (status.name) {
                        "Dubbed" -> "مدبلج"
                        "Subbed" -> "مترجم"
                        else -> "الحلقات"
                    }
                    SeasonGroup(
                        season = seasonNum,
                        name = label,
                        episodes = eps.mapIndexed { epIdx, ep -> ep.toEpisodeItem(ep.season ?: seasonNum, epIdx + 1, api) }
                    )
                }
                url to groups
            }
            else -> url to emptyList()
        }

        val mappedCast = actors.orEmpty().mapNotNull { actorData ->
            val actorName = actorData.actor.name.trim()
            if (actorName.isEmpty()) return@mapNotNull null
            val safeImg = actorData.actor.image
                ?.let { api.fixUrlNull(it) }
                ?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }
            val roleText = actorData.roleString?.takeIf { it.isNotBlank() }
                ?: when (actorData.role) {
                    com.lagradost.cloudstream3.ActorRole.Main -> "دور رئيسي"
                    com.lagradost.cloudstream3.ActorRole.Supporting -> "دور مساعد"
                    else -> null
                }
            com.ciflix.app.domain.model.CastMember(
                name = actorName,
                role = roleText,
                profileImageUrl = safeImg
            )
        }

        val mappedRecommendations = recommendations.orEmpty()
            .map { it.toMediaItem(pluginKey, api) }
            .filter { it.id != url && it.title.isNotBlank() }

        val mappedOriginalTitle = (this as? AnimeLoadResponse)
            ?.engName
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) }

        val scoreVal = score?.toDouble(10)?.takeIf { it > 0.0 }

        val realQualityTags = MediaDomainUtils.extractRealQualityTags(
            name,
            tags.orEmpty().joinToString(" ")
        )

        return MediaItem(
            id = url,
            sourceId = url,
            pluginId = pluginKey,
            pluginName = api.name,
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            type = resolvedType,
            title = name,
            originalTitle = mappedOriginalTitle,
            posterUrl = safePoster,
            backdropUrl = safeBackdrop ?: safePoster,
            description = plot?.takeIf { it.isNotBlank() },
            year = year,
            rating = scoreVal,
            ratingSource = if (scoreVal != null) api.name else null,
            runtimeMinutes = duration?.takeIf { it > 0 },
            ageRating = contentRating?.takeIf { it.isNotBlank() },
            genres = tags.orEmpty().filter { it.isNotBlank() },
            cast = mappedCast,
            similarItems = mappedRecommendations,
            imdbId = syncData["imdb"],
            tmdbId = syncData["tmdb"],
            seasons = seasons,
            sourceData = sourceData,
            apiName = api.name,
            qualityTags = realQualityTags
        )
    }

    private fun Episode.toEpisodeItem(defaultSeason: Int, fallbackIndex: Int, api: MainAPI): EpisodeItem {
        val seasonNum = season ?: defaultSeason
        val epNum = episode ?: fallbackIndex
        val titleText = name?.takeIf { it.isNotBlank() } ?: "الحلقة $epNum"
        val epThumb = posterUrl?.let { api.fixUrlNull(it) }?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }
        val formattedDate = date?.let { ms ->
            runCatching {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(ms))
            }.getOrNull()
        }
        return EpisodeItem(
            id = "${seasonNum}_${epNum}_${data.hashCode()}",
            season = seasonNum,
            episode = epNum,
            title = titleText,
            overview = description?.takeIf { it.isNotBlank() },
            thumbnailUrl = epThumb,
            released = formattedDate,
            runtimeMinutes = runTime?.takeIf { it > 0 },
            data = data
        )
    }

    private fun mapTvType(tvType: TvType?): MediaType = when (tvType) {
        TvType.Anime, TvType.AnimeMovie, TvType.OVA -> MediaType.ANIME
        TvType.TvSeries, TvType.Cartoon, TvType.AsianDrama -> MediaType.SERIES
        else -> MediaType.MOVIE
    }
}
