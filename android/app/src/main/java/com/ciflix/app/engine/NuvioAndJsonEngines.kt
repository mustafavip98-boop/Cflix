package com.ciflix.app.engine

import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.HomeSectionPagerDescriptor
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.PluginConnectionStatus
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.SeasonGroup
import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.domain.model.SubtitleTrack
import com.ciflix.app.domain.util.MediaDomainUtils
import com.ciflix.app.domain.util.SectionTitleSanitizer
import com.ciflix.app.plugins.JsonSourceAdapter
import com.ciflix.app.plugins.NuvioAddonAdapter
import com.ciflix.app.plugins.NuvioRepositoryAdapter
import com.ciflix.app.plugins.isCinemetaSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NuvioAndJsonEngines @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val nuvioAddonAdapter = NuvioAddonAdapter()
    private val nuvioRepoAdapter = NuvioRepositoryAdapter()
    private val jsonSourceAdapter = JsonSourceAdapter()

    suspend fun inspectAndBuildPlugin(rawUrl: String): PluginSource = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!MediaDomainUtils.isSafeHttpUrl(url)) {
            throw IllegalArgumentException("الرابط غير صالح. استخدم رابط http:// أو https://")
        }

        val rawJson = fetchJsonText(url)
        val root = json.parseToJsonElement(rawJson).jsonObject

        // Reject CloudStream Repositories here so they are handled natively by CloudStream CS3 section
        if (root.containsKey("pluginLists") && (root.containsKey("manifestVersion") || root.containsKey("name"))) {
            throw IllegalStateException("هذا الرابط هو مستودع CloudStream. أضفه من قسم «مستودعات CloudStream (CS3)» لتثبيت إضافات CS3.")
        }

        val isRepo = root.containsKey("plugins") || root.containsKey("addons")
        val isNuvioAddon = root.containsKey("resources") || root.containsKey("catalogs") ||
            root.containsKey("catalog") || root.containsKey("stream") || root.containsKey("id")

        val protocol = when {
            isRepo -> ProtocolKind.NUVIO_REPOSITORY
            isNuvioAddon && !root.containsKey("items") -> ProtocolKind.NUVIO_ADDON
            else -> ProtocolKind.JSON_SOURCE
        }

        val caps = when (protocol) {
            ProtocolKind.NUVIO_REPOSITORY -> nuvioRepoAdapter.inspectManifest(rawJson, url)
            ProtocolKind.NUVIO_ADDON -> nuvioAddonAdapter.inspectManifest(rawJson, url)
            ProtocolKind.JSON_SOURCE -> jsonSourceAdapter.inspectManifest(rawJson, url)
            ProtocolKind.CLOUDSTREAM_REPOSITORY -> error("Handled above")
        }

        val baseUrl = url.substringBeforeLast('/', url)
        val manifestId = root["id"]?.jsonPrimitive?.contentOrNull
            ?: "src_${url.hashCode().toUInt().toString(16)}"
        val name = root["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "مصدر ${protocol.name}"
        val desc = root["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val version = root["version"]?.jsonPrimitive?.contentOrNull ?: "1.0"
        val logo = root["logo"]?.jsonPrimitive?.contentOrNull
            ?.let { MediaDomainUtils.resolveRelativeOrAbsoluteUrl(it, url) }
            ?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) }

        val cinemeta = isCinemetaSource(rawJson, url)
        val resourcesText = root["resources"]?.toString().orEmpty()
        val hasCatalog = caps.supportsCatalog || root.containsKey("catalogs") || resourcesText.contains("catalog", true)
        val hasMeta = caps.supportsMeta || resourcesText.contains("meta", true)
        val hasStream = !cinemeta && (caps.supportsStream || resourcesText.contains("stream", true))
        val hasSearch = caps.supportsSearch || root["catalogs"]?.toString()?.contains("search", true) == true
        val metadataOnly = cinemeta || (hasCatalog && !hasStream)

        val status = when {
            protocol == ProtocolKind.NUVIO_REPOSITORY -> PluginConnectionStatus.REPO_INDEX
            metadataOnly -> PluginConnectionStatus.METADATA_ONLY
            hasCatalog && hasStream -> PluginConnectionStatus.CONNECTED
            hasCatalog || hasStream -> PluginConnectionStatus.PARTIAL
            else -> PluginConnectionStatus.ERROR
        }

        PluginSource(
            id = "src_${url.hashCode().toUInt().toString(16)}",
            manifestId = manifestId,
            name = name,
            description = desc,
            version = version,
            logoUrl = logo,
            sourceUrl = url,
            baseUrl = baseUrl,
            protocol = protocol,
            enabled = true,
            supportsCatalog = hasCatalog,
            supportsSearch = hasSearch,
            supportsMeta = hasMeta,
            supportsStream = hasStream,
            isMetadataOnly = metadataOnly,
            connectionStatus = status,
            runtimeConstraint = caps.runtimeConstraint,
            lastError = if (status == PluginConnectionStatus.ERROR) "لم يتم العثور على كتالوج أو مصدر بث صالح." else null,
            lastCheckedAtEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun fetchCatalogSections(plugin: PluginSource): List<HomeCatalogSection> = withContext(Dispatchers.IO) {
        if (!plugin.enabled || !plugin.supportsCatalog) return@withContext emptyList()
        val raw = fetchJsonText(plugin.sourceUrl)
        val root = json.parseToJsonElement(raw).jsonObject

        when (plugin.protocol) {
            ProtocolKind.JSON_SOURCE -> {
                val items = extractJsonMediaItems(root, plugin)
                if (items.isEmpty()) emptyList()
                else listOf(
                    HomeCatalogSection(
                        id = "${plugin.id}_json",
                        title = SectionTitleSanitizer.cleanSectionTitle(
                            rawTitle = root["title"]?.jsonPrimitive?.contentOrNull
                                ?: root["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            pluginName = plugin.name,
                            extraAliases = listOf(plugin.id, plugin.manifestId)
                        ),
                        pluginId = plugin.id,
                        pluginName = plugin.name,
                        protocol = plugin.protocol,
                        items = items
                    )
                )
            }
            ProtocolKind.NUVIO_ADDON -> {
                val sections = mutableListOf<HomeCatalogSection>()
                val catalogs = root["catalogs"] as? JsonArray
                if (catalogs != null) {
                    catalogs.take(6).forEach { catElem ->
                        val catObj = catElem.jsonObject
                        val catId = catObj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                        val catType = catObj["type"]?.jsonPrimitive?.contentOrNull ?: "movie"
                        val catName = catObj["name"]?.jsonPrimitive?.contentOrNull ?: plugin.name
                        val endpoint = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(
                            "/catalog/$catType/$catId.json",
                            plugin.baseUrl
                        )
                        runCatching {
                            val catJson = json.parseToJsonElement(fetchJsonText(endpoint)).jsonObject
                            val metas = catJson["metas"] as? JsonArray ?: catJson["items"] as? JsonArray
                            val mapped = metas?.mapNotNull { parseMediaObject(it.jsonObject, plugin, catType) }.orEmpty()
                            if (mapped.isNotEmpty()) {
                                sections.add(
                                    HomeCatalogSection(
                                        id = "${plugin.id}_${catType}_$catId",
                                        title = SectionTitleSanitizer.cleanSectionTitle(
                                            rawTitle = catName,
                                            pluginName = plugin.name,
                                            extraAliases = listOf(plugin.id, plugin.manifestId)
                                        ),
                                        pluginId = plugin.id,
                                        pluginName = plugin.name,
                                        protocol = plugin.protocol,
                                        items = mapped,
                                        totalCount = mapped.size,
                                        pager = HomeSectionPagerDescriptor(
                                            catalogType = catType,
                                            catalogId = catId,
                                            hasNext = mapped.size >= 15
                                        )
                                    )
                                )
                            }
                        }
                    }
                } else {
                    val catalogPath = root["catalog"]?.jsonPrimitive?.contentOrNull
                    if (!catalogPath.isNullOrBlank()) {
                        val endpoint = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(catalogPath, plugin.baseUrl)
                        val catJson = json.parseToJsonElement(fetchJsonText(endpoint)).jsonObject
                        val items = extractJsonMediaItems(catJson, plugin)
                        if (items.isNotEmpty()) {
                            sections.add(
                                HomeCatalogSection(
                                    id = "${plugin.id}_catalog",
                                    title = SectionTitleSanitizer.cleanSectionTitle(
                                        rawTitle = catJson["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                        pluginName = plugin.name,
                                        extraAliases = listOf(plugin.id, plugin.manifestId)
                                    ),
                                    pluginId = plugin.id,
                                    pluginName = plugin.name,
                                    protocol = plugin.protocol,
                                    items = items,
                                    totalCount = items.size
                                )
                            )
                        }
                    }
                }
                sections
            }
            else -> emptyList()
        }
    }

    suspend fun fetchCatalogPage(
        plugin: PluginSource,
        catalogType: String,
        catalogId: String,
        skip: Int
    ): SectionPageResult = withContext(Dispatchers.IO) {
        if (!plugin.enabled || plugin.protocol != ProtocolKind.NUVIO_ADDON) {
            return@withContext SectionPageResult(emptyList(), hasNext = false)
        }
        val endpoint = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(
            "/catalog/$catalogType/$catalogId/skip=$skip.json",
            plugin.baseUrl
        )
        runCatching {
            val catJson = json.parseToJsonElement(fetchJsonText(endpoint)).jsonObject
            val metas = catJson["metas"] as? JsonArray ?: catJson["items"] as? JsonArray
            val mapped = metas?.mapNotNull { parseMediaObject(it.jsonObject, plugin, catalogType) }.orEmpty()
            SectionPageResult(
                items = mapped,
                hasNext = mapped.size >= 15
            )
        }.getOrDefault(SectionPageResult(emptyList(), hasNext = false))
    }

    suspend fun search(plugin: PluginSource, query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        if (!plugin.enabled || query.isBlank()) return@withContext emptyList()
        val raw = fetchJsonText(plugin.sourceUrl)
        val root = json.parseToJsonElement(raw).jsonObject
        when (plugin.protocol) {
            ProtocolKind.JSON_SOURCE -> {
                val q = query.trim().lowercase()
                extractJsonMediaItems(root, plugin).filter {
                    it.title.lowercase().contains(q) ||
                        it.originalTitle?.lowercase()?.contains(q) == true ||
                        it.genres.any { g -> g.lowercase().contains(q) }
                }
            }
            ProtocolKind.NUVIO_ADDON -> {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val results = mutableListOf<MediaItem>()
                val catalogs = root["catalogs"] as? JsonArray
                catalogs?.take(2)?.forEach { catElem ->
                    val catObj = catElem.jsonObject
                    val catId = catObj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    val catType = catObj["type"]?.jsonPrimitive?.contentOrNull ?: "movie"
                    val endpoint = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(
                        "/catalog/$catType/$catId/search=$encoded.json",
                        plugin.baseUrl
                    )
                    runCatching {
                        val catJson = json.parseToJsonElement(fetchJsonText(endpoint)).jsonObject
                        val metas = catJson["metas"] as? JsonArray ?: return@runCatching
                        results.addAll(metas.mapNotNull { parseMediaObject(it.jsonObject, plugin, catType) })
                    }
                }
                results
            }
            else -> emptyList()
        }
    }

    suspend fun loadDetail(plugin: PluginSource, item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        if (plugin.protocol != ProtocolKind.NUVIO_ADDON) return@withContext item
        val typeStr = when (item.type) {
            MediaType.MOVIE -> "movie"
            MediaType.SERIES -> "series"
            MediaType.ANIME -> "anime"
        }
        val metaUrl = MediaDomainUtils.resolveRelativeOrAbsoluteUrl("/meta/$typeStr/${item.id}.json", plugin.baseUrl)
        return@withContext runCatching {
            val metaRoot = json.parseToJsonElement(fetchJsonText(metaUrl)).jsonObject
            val metaObj = metaRoot["meta"]?.jsonObject ?: metaRoot
            parseMediaObject(metaObj, plugin, typeStr) ?: item
        }.getOrDefault(item)
    }

    suspend fun extractStreams(plugin: PluginSource, item: MediaItem, episodeId: String?): List<StreamSource> =
        withContext(Dispatchers.IO) {
            if (!plugin.enabled || plugin.isMetadataOnly || !plugin.supportsStream) {
                return@withContext emptyList()
            }
            when (plugin.protocol) {
                ProtocolKind.JSON_SOURCE -> {
                    val raw = fetchJsonText(plugin.sourceUrl)
                    val root = json.parseToJsonElement(raw).jsonObject
                    val targetId = episodeId ?: item.id
                    val allEntries = (root["items"] as? JsonArray).orEmpty() +
                        (root["movies"] as? JsonArray).orEmpty() +
                        (root["series"] as? JsonArray).orEmpty()
                    val matched = allEntries.firstOrNull { el ->
                        el.jsonObject["id"]?.jsonPrimitive?.contentOrNull == item.id
                    }?.jsonObject ?: return@withContext emptyList()
                    val streamsArr = matched["streams"] as? JsonArray ?: return@withContext emptyList()
                    streamsArr.mapNotNull { s ->
                        val obj = s.jsonObject
                        val sUrl = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        if (!MediaDomainUtils.isSafeHttpUrl(sUrl)) return@mapNotNull null
                        val container = MediaDomainUtils.classifyStreamContainer(sUrl)
                        if (container == StreamContainer.HTML_REJECTED) return@mapNotNull null
                        StreamSource(
                            id = "${plugin.id}_${targetId}_${sUrl.hashCode()}",
                            pluginId = plugin.id,
                            pluginName = plugin.name,
                            protocol = plugin.protocol,
                            url = sUrl,
                            title = obj["title"]?.jsonPrimitive?.contentOrNull ?: obj["name"]?.jsonPrimitive?.contentOrNull ?: plugin.name,
                            quality = obj["quality"]?.jsonPrimitive?.contentOrNull,
                            container = container
                        )
                    }
                }
                ProtocolKind.NUVIO_ADDON -> {
                    val typeStr = when (item.type) {
                        MediaType.MOVIE -> "movie"
                        MediaType.SERIES -> "series"
                        MediaType.ANIME -> "series"
                    }
                    val streamTarget = episodeId ?: item.imdbId ?: item.id
                    val endpoint = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(
                        "/stream/$typeStr/$streamTarget.json",
                        plugin.baseUrl
                    )
                    val root = json.parseToJsonElement(fetchJsonText(endpoint)).jsonObject
                    val streams = root["streams"] as? JsonArray ?: return@withContext emptyList()
                    streams.mapNotNull { el ->
                        val obj = el.jsonObject
                        val sUrl = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        if (!MediaDomainUtils.isSafeHttpUrl(sUrl)) return@mapNotNull null
                        val container = MediaDomainUtils.classifyStreamContainer(sUrl)
                        if (container == StreamContainer.HTML_REJECTED) return@mapNotNull null
                        val headersMap = (obj["behaviorHints"] as? JsonObject)
                            ?.get("proxyHeaders")
                            ?.let { it as? JsonObject }
                            ?.get("request")
                            ?.let { it as? JsonObject }
                            ?.entries
                            ?.mapNotNull { (k, v) -> v.jsonPrimitive.contentOrNull?.let { k to it } }
                            ?.toMap()
                            .orEmpty()
                        val subtitles = (obj["subtitles"] as? JsonArray)?.mapNotNull { subEl ->
                            val subObj = subEl.jsonObject
                            val subUrl = subObj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                            if (!MediaDomainUtils.isSafeHttpUrl(subUrl)) return@mapNotNull null
                            val lang = subObj["lang"]?.jsonPrimitive?.contentOrNull ?: "und"
                            SubtitleTrack(
                                id = subObj["id"]?.jsonPrimitive?.contentOrNull ?: "${lang}_${subUrl.hashCode()}",
                                url = subUrl,
                                lang = lang,
                                label = subObj["label"]?.jsonPrimitive?.contentOrNull ?: lang.uppercase()
                            )
                        }.orEmpty()
                        StreamSource(
                            id = "${plugin.id}_${streamTarget}_${sUrl.hashCode()}",
                            pluginId = plugin.id,
                            pluginName = plugin.name,
                            protocol = plugin.protocol,
                            url = sUrl,
                            title = obj["title"]?.jsonPrimitive?.contentOrNull ?: obj["name"]?.jsonPrimitive?.contentOrNull ?: plugin.name,
                            quality = obj["quality"]?.jsonPrimitive?.contentOrNull,
                            container = container,
                            headers = headersMap,
                            subtitles = subtitles
                        )
                    }
                }
                else -> emptyList()
            }
        }

    private fun extractJsonMediaItems(root: JsonObject, plugin: PluginSource): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        (root["items"] as? JsonArray)?.forEach { parseMediaObject(it.jsonObject, plugin, null)?.let(result::add) }
        (root["movies"] as? JsonArray)?.forEach { parseMediaObject(it.jsonObject, plugin, "movie")?.let(result::add) }
        (root["series"] as? JsonArray)?.forEach { parseMediaObject(it.jsonObject, plugin, "series")?.let(result::add) }
        return result
    }

    private fun parseMediaObject(obj: JsonObject, plugin: PluginSource, fallbackType: String?): MediaItem? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val title = obj["name"]?.jsonPrimitive?.contentOrNull
            ?: obj["title"]?.jsonPrimitive?.contentOrNull
            ?: return null
        val rawType = (obj["type"]?.jsonPrimitive?.contentOrNull ?: fallbackType ?: "movie").lowercase()
        val mediaType = when {
            rawType.contains("anime") -> MediaType.ANIME
            rawType.contains("series") || rawType.contains("tv") -> MediaType.SERIES
            else -> MediaType.MOVIE
        }

        val videos = (obj["videos"] as? JsonArray)?.mapNotNull { vid ->
            val v = vid.jsonObject
            val epId = v["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val season = v["season"]?.jsonPrimitive?.intOrNull ?: 1
            val epNum = v["episode"]?.jsonPrimitive?.intOrNull ?: 1
            val epTitle = v["title"]?.jsonPrimitive?.contentOrNull ?: v["name"]?.jsonPrimitive?.contentOrNull ?: "الحلقة $epNum"
            EpisodeItem(
                id = epId,
                season = season,
                episode = epNum,
                title = epTitle,
                overview = v["overview"]?.jsonPrimitive?.contentOrNull,
                thumbnailUrl = v["thumbnail"]?.jsonPrimitive?.contentOrNull,
                released = v["released"]?.jsonPrimitive?.contentOrNull,
                data = epId
            )
        }.orEmpty()

        val seasons = videos.groupBy { it.season }.toSortedMap().map { (s, eps) ->
            SeasonGroup(season = s, name = "الموسم $s", episodes = eps.sortedBy { it.episode })
        }

        val poster = obj["poster"]?.jsonPrimitive?.contentOrNull ?: obj["posterUrl"]?.jsonPrimitive?.contentOrNull
        val backdrop = obj["background"]?.jsonPrimitive?.contentOrNull ?: obj["backdropUrl"]?.jsonPrimitive?.contentOrNull

        val rawQuality = obj["quality"]?.jsonPrimitive?.contentOrNull
            ?: obj["videoQuality"]?.jsonPrimitive?.contentOrNull
        val streamQualities = (obj["streams"] as? JsonArray)
            ?.mapNotNull { it.jsonObject["quality"]?.jsonPrimitive?.contentOrNull }
            ?.joinToString(" ")
        val realQualityTags = MediaDomainUtils.extractRealQualityTags(rawQuality, streamQualities, title)

        return MediaItem(
            id = id,
            sourceId = id,
            pluginId = plugin.id,
            pluginName = plugin.name,
            protocol = plugin.protocol,
            type = mediaType,
            title = title,
            originalTitle = obj["originalTitle"]?.jsonPrimitive?.contentOrNull,
            posterUrl = poster?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) },
            backdropUrl = backdrop?.takeIf { MediaDomainUtils.isSafeHttpUrl(it) },
            description = obj["description"]?.jsonPrimitive?.contentOrNull ?: obj["plot"]?.jsonPrimitive?.contentOrNull,
            year = obj["year"]?.jsonPrimitive?.intOrNull ?: obj["releaseInfo"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull(),
            rating = obj["imdbRating"]?.jsonPrimitive?.doubleOrNull ?: obj["rating"]?.jsonPrimitive?.doubleOrNull,
            genres = (obj["genres"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
            imdbId = obj["imdb_id"]?.jsonPrimitive?.contentOrNull ?: id.takeIf { it.startsWith("tt") },
            seasons = seasons,
            sourceData = id,
            qualityTags = realQualityTags
        )
    }

    private fun fetchJsonText(url: String): String {
        val req = Request.Builder().url(url).header("Accept", "application/json, */*").build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val ct = resp.header("Content-Type").orEmpty()
            if (body.isBlank() || MediaDomainUtils.isHtmlResponse(ct, body)) {
                throw IOException("الرابط لم يُرجع استجابة JSON صالحة.")
            }
            return body
        }
    }
}
