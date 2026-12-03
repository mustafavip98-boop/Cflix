package com.lagradost.cloudstream3

import com.ciflix.app.domain.util.MediaDomainUtils
import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.json.JsonMapper
import com.fasterxml.jackson.module.kotlin.kotlinModule
import com.lagradost.cloudstream3.utils.Coroutines
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.Qualities
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale

const val AllLanguagesName = "universal"
const val USER_AGENT =
    "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"

class ErrorLoadingException(message: String? = null) : Exception(message)

val json: Json = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

val mapper: JsonMapper = JsonMapper.builder()
    .addModule(kotlinModule())
    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
    .configure(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT, true)
    .configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, false)
    .build()

object APIHolder {
    val unixTimeMS: Long
        get() = System.currentTimeMillis()
    val unixTime: Long
        get() = unixTimeMS / 1000L

    val allProviders = Coroutines.atomicListOf<MainAPI>()
    var apis = Coroutines.atomicListOf<MainAPI>()
    var apiMap: Map<String, Int>? = null

    fun initAll() {
        allProviders.withLock { list ->
            list.forEach { it.init() }
        }
        apiMap = null
    }

    fun addPluginMapping(plugin: MainAPI) {
        apis.withLock { list ->
            if (list.none { it === plugin }) list.add(plugin)
            apiMap = list.mapIndexed { idx, api -> api.name to idx }.toMap()
        }
    }

    fun removePluginMapping(plugin: MainAPI) {
        apis.withLock { list ->
            list.removeAll { it === plugin }
            apiMap = list.mapIndexed { idx, api -> api.name to idx }.toMap()
        }
    }

    fun clearPluginProviders(pluginFilename: String) {
        allProviders.withLock { list ->
            list.removeAll { it.sourcePlugin == pluginFilename }
        }
        apis.withLock { list ->
            list.removeAll { it.sourcePlugin == pluginFilename }
            apiMap = list.mapIndexed { idx, api -> api.name to idx }.toMap()
        }
    }

    fun getApiFromNameNull(apiName: String?): MainAPI? {
        if (apiName == null) return null
        return allProviders.withLock { list ->
            list.firstOrNull { it.name == apiName }
        }
    }

    fun getApiFromUrlNull(url: String?): MainAPI? {
        if (url == null) return null
        return allProviders.withLock { list ->
            list.firstOrNull { url.startsWith(it.mainUrl) }
        }
    }

    fun String.capitalize(): String {
        return replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}

@Serializable
class Score private constructor(
    @JsonProperty("data") @SerialName("data") private val data: Int
) {
    override fun hashCode(): Int = data.hashCode()
    override fun equals(other: Any?): Boolean = other is Score && data == other.data

    fun toByte(maxScore: Int = 10): Byte = toLong(maxScore).toByte()
    fun toInt(maxScore: Int = 10): Int = toLong(maxScore).toInt()
    fun toLong(maxScore: Int = 10): Long = (data.toLong() * maxScore.toLong()) / MAX.toLong()
    fun toFloat(maxScore: Int = 10): Float = (data.toFloat() / MAX.toFloat()) * maxScore.toFloat()
    fun toDouble(maxScore: Int = 10): Double = (data.toDouble() / MAX.toDouble()) * maxScore.toDouble()

    companion object {
        const val MAX = 1_000_000_000

        fun from(score: Int?, max: Int = 10): Score? {
            if (score == null || max <= 0) return null
            val scaled = ((score.toDouble() / max.toDouble()).coerceIn(0.0, 1.0) * MAX).toInt()
            return Score(scaled)
        }

        fun from10(score: Double?): Score? {
            if (score == null) return null
            val scaled = ((score / 10.0).coerceIn(0.0, 1.0) * MAX).toInt()
            return Score(scaled)
        }

        fun from10(score: Float?): Score? = from10(score?.toDouble())
        fun from10(score: String?): Score? = from10(score?.toDoubleOrNull())
        fun from100(score: Int?): Score? = from(score, 100)
    }
}

enum class TvType(val value: Int) {
    Movie(1),
    AnimeMovie(2),
    TvSeries(3),
    Cartoon(4),
    Anime(5),
    OVA(6),
    Torrent(7),
    Documentary(8),
    AsianDrama(9),
    Live(10),
    NSFW(11),
    Others(12),
    Music(13),
    AudioBook(14),
    CustomMedia(15),
    Audio(16),
    Podcast(17),
    Video(18)
}

fun TvType.isMovieType(): Boolean = when (this) {
    TvType.Movie, TvType.AnimeMovie, TvType.Live, TvType.Torrent, TvType.Video -> true
    else -> false
}

enum class ShowStatus {
    Completed,
    Ongoing
}

enum class DubStatus(val id: Int) {
    None(-1),
    Subbed(1),
    Dubbed(0)
}

enum class SearchQuality(val value: Int) {
    Cam(1),
    CamRip(2),
    HdCam(3),
    Telesync(4),
    WorkPrint(5),
    Telecine(6),
    HQ(7),
    HD(8),
    HDR(9),
    BlueRay(10),
    DVD(11),
    SD(12),
    FourK(13),
    UHD(14),
    SDR(15),
    WebRip(16)
}

enum class VPNStatus { None, MightBeNeeded, Torrent }
enum class ProviderType { DirectProvider, MetaProvider }
enum class SyncIdName { Simkl, Imdb, Tmdb, Trakt, MyAnimeList, AniList }

enum class ActorRole { Main, Supporting, Background }

data class Actor(val name: String, val image: String? = null)

data class ActorData(
    val actor: Actor,
    val role: ActorRole? = null,
    val roleString: String? = null,
    val voiceActor: Actor? = null
)

data class TrailerData(
    val extractorUrl: String,
    val referer: String? = null,
    val raw: Boolean = false,
    val headers: Map<String, String> = emptyMap()
)

data class SeasonData(
    val season: Int,
    val name: String? = null
)

data class NextAiring(
    val episode: Int,
    val unixTime: Long,
    val season: Int? = null
)

interface IDownloadableMinimum {
    val url: String
    val referer: String
    val headers: Map<String, String>
}

data class SubtitleFile(
    var lang: String,
    var url: String,
    var headers: Map<String, String>? = null
) {
    constructor(lang: String, url: String) : this(lang = lang, url = url, headers = null)
}

suspend fun newSubtitleFile(
    lang: String,
    url: String,
    initializer: suspend SubtitleFile.() -> Unit = {}
): SubtitleFile {
    val sf = SubtitleFile(lang = lang, url = url, headers = null)
    sf.initializer()
    return sf
}

data class MainPageData(
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false
)

data class MainPageRequest(
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false
)

fun mainPage(url: String, name: String, horizontalImages: Boolean = false): MainPageData =
    MainPageData(name = name, data = url, horizontalImages = horizontalImages)

fun mainPageOf(vararg elements: MainPageData): List<MainPageData> = elements.toList()

fun mainPageOf(vararg elements: Pair<String, String>): List<MainPageData> =
    elements.map { (url, name) -> MainPageData(name = name, data = url) }

data class HomePageList(
    val name: String,
    var list: List<SearchResponse>,
    val isHorizontalImages: Boolean = false
)

data class HomePageResponse(
    val items: List<HomePageList>,
    val hasNext: Boolean = false
)

data class SearchResponseList(
    val items: List<SearchResponse>,
    val hasNext: Boolean = false
)

fun newHomePageResponse(
    name: String,
    list: List<SearchResponse>,
    hasNext: Boolean? = null
): HomePageResponse = HomePageResponse(listOf(HomePageList(name, list)), hasNext ?: false)

fun newHomePageResponse(
    list: HomePageList,
    hasNext: Boolean = false
): HomePageResponse = HomePageResponse(listOf(list), hasNext)

fun newHomePageResponse(
    list: List<HomePageList>,
    hasNext: Boolean? = null
): HomePageResponse = HomePageResponse(list, hasNext ?: false)

fun newSearchResponseList(
    items: List<SearchResponse>,
    hasNext: Boolean? = null
): SearchResponseList = SearchResponseList(items, hasNext ?: false)

interface SearchResponse {
    val name: String
    val url: String
    val apiName: String
    var type: TvType?
    var posterUrl: String?
    var posterHeaders: Map<String, String>?
    var id: Int?
    var quality: SearchQuality?
    var score: Score?
}

data class MovieSearchResponse(
    override val name: String,
    override val url: String,
    override val apiName: String,
    override var type: TvType? = null,
    override var posterUrl: String? = null,
    var year: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class TvSeriesSearchResponse(
    override val name: String,
    override val url: String,
    override val apiName: String,
    override var type: TvType? = null,
    override var posterUrl: String? = null,
    var year: Int? = null,
    var episodes: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class AnimeSearchResponse(
    override val name: String,
    override val url: String,
    override val apiName: String,
    override var type: TvType? = null,
    override var posterUrl: String? = null,
    var year: Int? = null,
    var dubStatus: MutableSet<DubStatus>? = null,
    var otherName: String? = null,
    var episodes: MutableMap<DubStatus, Int> = mutableMapOf(),
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class LiveSearchResponse(
    override val name: String,
    override val url: String,
    override val apiName: String,
    override var type: TvType? = TvType.Live,
    override var posterUrl: String? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

data class TorrentSearchResponse(
    override val name: String,
    override val url: String,
    override val apiName: String,
    override var type: TvType? = TvType.Torrent,
    override var posterUrl: String? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    override var score: Score? = null
) : SearchResponse

fun AnimeSearchResponse.addDubStatus(status: DubStatus, episodes: Int? = null) {
    val set = dubStatus ?: mutableSetOf<DubStatus>().also { dubStatus = it }
    set.add(status)
    if (this.type?.isMovieType() != true && episodes != null && episodes > 0) {
        this.episodes[status] = episodes
    }
}

interface LoadResponse {
    var name: String
    var url: String
    var apiName: String
    var type: TvType
    var posterUrl: String?
    var year: Int?
    var plot: String?
    var score: Score?
    var tags: List<String>?
    var duration: Int?
    var trailers: MutableList<TrailerData>
    var recommendations: List<SearchResponse>?
    var actors: List<ActorData>?
    var comingSoon: Boolean
    var syncData: MutableMap<String, String>
    var posterHeaders: Map<String, String>?
    var backgroundPosterUrl: String?
    var logoUrl: String?
    var contentRating: String?
    var uniqueUrl: String

    companion object {
        @JvmStatic
        fun LoadResponse.addActors(actors: List<String>?) {
            this.actors = actors?.map { ActorData(Actor(it)) }
        }

        @JvmStatic
        @JvmName("addActorsData")
        fun LoadResponse.addActors(actors: List<Pair<Actor, ActorRole>>?) {
            this.actors = actors?.map { ActorData(it.first, role = it.second) }
        }

        @JvmStatic
        fun LoadResponse.addTrailer(trailerUrl: String?) {
            if (!trailerUrl.isNullOrBlank()) {
                trailers.add(TrailerData(trailerUrl))
            }
        }

        @JvmStatic
        fun LoadResponse.addTrailer(trailerUrls: List<String>?) {
            trailerUrls?.forEach { addTrailer(it) }
        }

        @JvmStatic
        fun LoadResponse.addImdbId(id: String?) {
            if (!id.isNullOrBlank()) syncData["imdb"] = id
        }

        @JvmStatic
        fun LoadResponse.addTMDbId(id: String?) {
            if (!id.isNullOrBlank()) syncData["tmdb"] = id
        }

        @JvmStatic
        fun LoadResponse.addAniListId(id: Int?) {
            if (id != null) syncData["anilist"] = id.toString()
        }

        @JvmStatic
        fun LoadResponse.addMalId(id: Int?) {
            if (id != null) syncData["mal"] = id.toString()
        }

        @JvmStatic
        fun LoadResponse.addDuration(input: String?) {
            val mins = input?.filter { it.isDigit() }?.toIntOrNull()
            if (mins != null) duration = mins
        }

        @JvmStatic
        fun LoadResponse.addPoster(url: String?, headers: Map<String, String>? = null) {
            posterUrl = url
            posterHeaders = headers
        }
    }
}

data class MovieLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType,
    var dataUrl: String,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    override var duration: Int? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var contentRating: String? = null,
    override var uniqueUrl: String = url
) : LoadResponse

data class TvSeriesLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType,
    var episodes: List<Episode>,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    var showStatus: ShowStatus? = null,
    override var score: Score? = null,
    override var tags: List<String>? = null,
    override var duration: Int? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    var nextAiring: NextAiring? = null,
    var seasonNames: List<SeasonData>? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var contentRating: String? = null,
    override var uniqueUrl: String = url
) : LoadResponse

data class AnimeLoadResponse(
    var engName: String? = null,
    var japName: String? = null,
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    var episodes: MutableMap<DubStatus, List<Episode>> = mutableMapOf(),
    var showStatus: ShowStatus? = null,
    override var plot: String? = null,
    override var tags: List<String>? = null,
    var synonyms: List<String>? = null,
    override var score: Score? = null,
    override var duration: Int? = null,
    override var trailers: MutableList<TrailerData> = mutableListOf(),
    override var recommendations: List<SearchResponse>? = null,
    override var actors: List<ActorData>? = null,
    override var comingSoon: Boolean = false,
    override var syncData: MutableMap<String, String> = mutableMapOf(),
    override var posterHeaders: Map<String, String>? = null,
    var nextAiring: NextAiring? = null,
    var seasonNames: List<SeasonData>? = null,
    override var backgroundPosterUrl: String? = null,
    override var logoUrl: String? = null,
    override var contentRating: String? = null,
    override var uniqueUrl: String = url
) : LoadResponse

fun AnimeLoadResponse.addEpisodes(status: DubStatus, episodes: List<Episode>) {
    this.episodes[status] = episodes
}

data class Episode(
    var data: String,
    var name: String? = null,
    var season: Int? = null,
    var episode: Int? = null,
    var posterUrl: String? = null,
    var score: Score? = null,
    var description: String? = null,
    var date: Long? = null,
    var runTime: Int? = null
)

fun Episode.addDate(date: String?, format: String = "yyyy-MM-dd") {
    if (date.isNullOrBlank()) return
    runCatching {
        val parser = SimpleDateFormat(format, Locale.US)
        this.date = parser.parse(date)?.time
    }
}

fun MainAPI.newMovieSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Movie,
    fix: Boolean = true,
    initializer: MovieSearchResponse.() -> Unit = {}
): MovieSearchResponse {
    val builder = MovieSearchResponse(name, if (fix) fixUrl(url) else url, this.name, type)
    builder.initializer()
    return builder
}

fun MainAPI.newTvSeriesSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.TvSeries,
    fix: Boolean = true,
    initializer: TvSeriesSearchResponse.() -> Unit = {}
): TvSeriesSearchResponse {
    val builder = TvSeriesSearchResponse(name, if (fix) fixUrl(url) else url, this.name, type)
    builder.initializer()
    return builder
}

fun MainAPI.newAnimeSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Anime,
    fix: Boolean = true,
    initializer: AnimeSearchResponse.() -> Unit = {}
): AnimeSearchResponse {
    val builder = AnimeSearchResponse(name, if (fix) fixUrl(url) else url, this.name, type)
    builder.initializer()
    return builder
}

fun MainAPI.newLiveSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Live,
    fix: Boolean = true,
    initializer: LiveSearchResponse.() -> Unit = {}
): LiveSearchResponse {
    val builder = LiveSearchResponse(name, if (fix) fixUrl(url) else url, this.name, type)
    builder.initializer()
    return builder
}

fun MainAPI.newTorrentSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Torrent,
    fix: Boolean = true,
    initializer: TorrentSearchResponse.() -> Unit = {}
): TorrentSearchResponse {
    val builder = TorrentSearchResponse(name, if (fix) fixUrl(url) else url, this.name, type)
    builder.initializer()
    return builder
}

suspend fun MainAPI.newMovieLoadResponse(
    name: String,
    url: String,
    type: TvType,
    dataUrl: String,
    initializer: suspend MovieLoadResponse.() -> Unit = {}
): MovieLoadResponse {
    val builder = MovieLoadResponse(
        name = name,
        url = url,
        apiName = this.name,
        type = type,
        dataUrl = dataUrl,
        comingSoon = dataUrl.isBlank()
    )
    builder.initializer()
    return builder
}

suspend fun MainAPI.newTvSeriesLoadResponse(
    name: String,
    url: String,
    type: TvType,
    episodes: List<Episode>,
    initializer: suspend TvSeriesLoadResponse.() -> Unit = {}
): TvSeriesLoadResponse {
    val builder = TvSeriesLoadResponse(
        name = name,
        url = url,
        apiName = this.name,
        type = type,
        episodes = episodes,
        comingSoon = episodes.isEmpty()
    )
    builder.initializer()
    return builder
}

suspend fun MainAPI.newAnimeLoadResponse(
    name: String,
    url: String,
    type: TvType,
    comingSoonIfBlank: Boolean = true,
    initializer: suspend AnimeLoadResponse.() -> Unit = {}
): AnimeLoadResponse {
    val builder = AnimeLoadResponse(
        name = name,
        url = url,
        apiName = this.name,
        type = type
    )
    builder.initializer()
    if (comingSoonIfBlank) {
        builder.comingSoon = builder.episodes.isEmpty()
    }
    return builder
}

fun MainAPI.newEpisode(
    url: String,
    initializer: Episode.() -> Unit = {},
    fix: Boolean = true
): Episode {
    val builder = Episode(data = if (fix) fixUrl(url) else url)
    builder.initializer()
    return builder
}

fun <T> MainAPI.newEpisode(
    data: T,
    initializer: Episode.() -> Unit = {}
): Episode {
    val encoded = if (data is String) data else mapper.writeValueAsString(data)
    val builder = Episode(data = encoded)
    builder.initializer()
    return builder
}

fun base64Decode(string: String): String {
    val bytes = java.util.Base64.getMimeDecoder().decode(string.trim())
    return String(bytes, Charsets.ISO_8859_1)
}

fun base64Encode(array: ByteArray): String = java.util.Base64.getEncoder().encodeToString(array)

fun fetchUrls(text: String?): List<String> {
    if (text.isNullOrEmpty()) return emptyList()
    val linkRegex = Regex("""(https?://(www\.)?[-a-zA-Z0-9@:%._+~#=]{1,256}\.[a-zA-Z0-9()]{1,6}\b([-a-zA-Z0-9()@:%_+.~#?&/=]*))""")
    return linkRegex.findAll(text).map { it.value.trim().removeSurrounding("\"") }.toList()
}

fun getQualityFromString(string: String?): SearchQuality? {
    val check = (string ?: return null).trim().lowercase().replace(" ", "")
    return when {
        check.contains("4k") || check.contains("2160") -> SearchQuality.FourK
        check.contains("uhd") -> SearchQuality.UHD
        check.contains("hdr") -> SearchQuality.HDR
        check.contains("bluray") || check.contains("bdrip") -> SearchQuality.BlueRay
        check.contains("webrip") || check.contains("web-dl") -> SearchQuality.WebRip
        check.contains("1080") || check.contains("hd") -> SearchQuality.HD
        check.contains("dvd") -> SearchQuality.DVD
        check.contains("sd") || check.contains("480") -> SearchQuality.SD
        check.contains("camrip") -> SearchQuality.CamRip
        check.contains("hdcam") -> SearchQuality.HdCam
        check.contains("cam") -> SearchQuality.Cam
        check.contains("hq") -> SearchQuality.HQ
        else -> null
    }
}

abstract class MainAPI {
    open var name = "NONE"
    open var mainUrl = "NONE"
    open var storedCredentials: String? = null
    open var canBeOverridden: Boolean = true
    open var sequentialMainPage: Boolean = false
    open var sequentialMainPageDelay: Long = 0L
    open var sequentialMainPageScrollDelay: Long = 0L
    var lastHomepageRequest: Long = 0L
    open var lang = "en"
    open val instantLinkLoading = false
    open val hasChromecastSupport = true
    open val hasDownloadSupport = true
    open val usesWebView = false
    var sourcePlugin: String? = null
    open val hasMainPage = false
    open val hasQuickSearch = false
    open val loadLinksTimeoutMs: Long? = null
    open val getMainPageTimeoutMs: Long? = null
    open val searchTimeoutMs: Long? = null
    open val quickSearchTimeoutMs: Long? = null
    open val loadTimeoutMs: Long? = null
    open val supportedSyncNames = setOf<SyncIdName>()
    open val supportedTypes = setOf(
        TvType.Movie,
        TvType.TvSeries,
        TvType.Cartoon,
        TvType.Anime,
        TvType.OVA
    )
    open val vpnStatus = VPNStatus.None
    open val providerType = ProviderType.DirectProvider
    open val mainPage = listOf(MainPageData("", "", false))

    open fun init() {}

    open suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? {
        throw NotImplementedError()
    }

    open suspend fun search(query: String, page: Int): SearchResponseList? {
        val searchResults = search(query) ?: return null
        return newSearchResponseList(searchResults, false)
    }

    open suspend fun search(query: String): List<SearchResponse>? {
        throw NotImplementedError()
    }

    open suspend fun quickSearch(query: String): List<SearchResponse>? {
        return search(query)
    }

    open suspend fun load(url: String): LoadResponse? {
        throw NotImplementedError()
    }

    open suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        throw NotImplementedError()
    }

    open suspend fun getLoadUrl(name: SyncIdName, id: String): String? = null

    fun fixUrlNull(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return fixUrl(url)
    }

    fun fixUrl(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        if (trimmed.startsWith("//")) return "https:$trimmed"
        val base = mainUrl.trimEnd('/')
        if (base.isEmpty() || base == "NONE") return trimmed
        return try {
            val baseUri = URI(base)
            if (trimmed.startsWith("/")) {
                "${baseUri.scheme}://${baseUri.authority}$trimmed"
            } else {
                "$base/${trimmed.trimStart('/')}"
            }
        } catch (_: Throwable) {
            MediaDomainUtils.resolveRelativeOrAbsoluteUrl(trimmed, base)
        }
    }

    @JsonIgnore
    fun isSafeToLoad(): Boolean = mainUrl.isNotBlank() && mainUrl != "NONE"
}
