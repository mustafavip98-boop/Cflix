package com.lagradost.cloudstream3.utils

import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.util.MediaDomainUtils
import com.fasterxml.jackson.annotation.JsonIgnore
import com.lagradost.cloudstream3.IDownloadableMinimum
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mvvm.logError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

val INFER_TYPE: ExtractorLinkType? = null

@Serializable
data class AudioFile(
    val url: String,
    val label: String? = null,
    val lang: String? = null,
    val headers: Map<String, String> = emptyMap()
)

enum class ExtractorLinkType {
    VIDEO,
    M3U8,
    DASH,
    TORRENT,
    MAGNET;

    @JsonIgnore
    fun getMimeType(): String {
        return when (this) {
            VIDEO -> "video/mp4"
            M3U8 -> "application/x-mpegURL"
            DASH -> "application/dash+xml"
            TORRENT -> "application/x-bittorrent"
            MAGNET -> "application/x-bittorrent"
        }
    }
}

enum class Qualities(var value: Int, val defaultPriority: Int) {
    Unknown(400, 4),
    P144(144, 0),
    P240(240, 2),
    P360(360, 3),
    P480(480, 4),
    P720(720, 5),
    P1080(1080, 6),
    P1440(1440, 7),
    P2160(2160, 8);

    companion object {
        fun getStringByInt(qual: Int?): String {
            return when (qual) {
                0 -> "Auto"
                Unknown.value -> ""
                P2160.value -> "4K"
                null -> ""
                else -> "${qual}p"
            }
        }

        fun getStringByIntFull(quality: Int): String {
            return when (quality) {
                0 -> "Auto"
                Unknown.value -> "Unknown"
                P2160.value -> "4K"
                else -> "${quality}p"
            }
        }
    }
}

fun getQualityFromName(qualityName: String?): Int {
    if (qualityName == null) return Qualities.Unknown.value
    val match = qualityName.lowercase().replace("p", "").trim()
    return when {
        match == "4k" || match == "2160" || match == "uhd" -> Qualities.P2160.value
        match == "1440" || match == "2k" -> Qualities.P1440.value
        match == "1080" || match == "fhd" || match == "fullhd" -> Qualities.P1080.value
        match == "720" || match == "hd" -> Qualities.P720.value
        match == "480" || match == "sd" -> Qualities.P480.value
        match == "360" -> Qualities.P360.value
        match == "240" -> Qualities.P240.value
        match == "144" -> Qualities.P144.value
        else -> match.toIntOrNull() ?: Qualities.Unknown.value
    }
}

private fun inferTypeFromUrl(url: String): ExtractorLinkType {
    return when (MediaDomainUtils.classifyStreamContainer(url)) {
        StreamContainer.HLS -> ExtractorLinkType.M3U8
        StreamContainer.DASH -> ExtractorLinkType.DASH
        else -> ExtractorLinkType.VIDEO
    }
}

@Serializable
open class ExtractorLink(
    @SerialName("source") open val source: String,
    @SerialName("name") open val name: String,
    @SerialName("url") override val url: String,
    @SerialName("referer") override var referer: String,
    @SerialName("quality") open var quality: Int,
    @SerialName("headers") override var headers: Map<String, String> = mapOf(),
    @SerialName("extractorData") open var extractorData: String? = null,
    @SerialName("type") open var type: ExtractorLinkType,
    @SerialName("audioTracks") open var audioTracks: List<AudioFile> = emptyList()
) : IDownloadableMinimum {

    @Deprecated("Use newExtractorLink", level = DeprecationLevel.WARNING)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String = "",
        quality: Int = Qualities.Unknown.value,
        isM3u8: Boolean = false,
        headers: Map<String, String> = mapOf(),
        extractorData: String? = null
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer,
        quality = quality,
        headers = headers,
        extractorData = extractorData,
        type = if (isM3u8) ExtractorLinkType.M3U8 else inferTypeFromUrl(url)
    )

    @Deprecated("Use newExtractorLink", level = DeprecationLevel.WARNING)
    constructor(
        source: String,
        name: String,
        url: String,
        referer: String? = null,
        quality: Int? = null,
        type: ExtractorLinkType? = INFER_TYPE,
        headers: Map<String, String> = mapOf(),
        extractorData: String? = null
    ) : this(
        source = source,
        name = name,
        url = url,
        referer = referer.orEmpty(),
        quality = quality ?: Qualities.Unknown.value,
        headers = headers,
        extractorData = extractorData,
        type = type ?: inferTypeFromUrl(url)
    )

    @get:JsonIgnore
    val isM3u8: Boolean
        get() = type == ExtractorLinkType.M3U8

    @get:JsonIgnore
    val isDash: Boolean
        get() = type == ExtractorLinkType.DASH

    @JsonIgnore
    fun getAllHeaders(): Map<String, String> {
        if (referer.isBlank()) return headers
        return if (headers.keys.none { it.equals("referer", ignoreCase = true) }) {
            headers + mapOf("Referer" to referer)
        } else {
            headers
        }
    }
}

@Suppress("DEPRECATION")
suspend fun newExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType? = null,
    initializer: suspend ExtractorLink.() -> Unit = {}
): ExtractorLink {
    val link = ExtractorLink(
        source = source,
        name = name,
        url = url,
        referer = "",
        quality = Qualities.Unknown.value,
        headers = mapOf(),
        extractorData = null,
        type = type ?: inferTypeFromUrl(url)
    )
    link.initializer()
    return link
}

abstract class ExtractorApi {
    abstract val name: String
    abstract val mainUrl: String
    abstract val requiresReferer: Boolean
    var sourcePlugin: String? = null

    open suspend fun getUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        getUrl(url, referer)?.forEach(callback)
    }

    open suspend fun getUrl(url: String, referer: String? = null): List<ExtractorLink>? = null

    suspend fun getSafeUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        try {
            getUrl(url, referer, subtitleCallback, callback)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logError(t)
        }
    }

    fun getExtractorUrl(id: String): String = "$mainUrl/$id"
}

val extractorApis: AtomicMutableList<ExtractorApi> = Coroutines.atomicListOf()

private val schemaStripRegex = Regex("""^(https?:)?//(www\.)?""", RegexOption.IGNORE_CASE)
private val directMediaUrlRegex = Regex(
    """(https?://[^\s"'<>]+?\.(?:m3u8|mpd|mp4|webm|mkv)(?:\?[^\s"'<>]*)?)""",
    RegexOption.IGNORE_CASE
)

suspend fun loadExtractor(
    url: String,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (ExtractorLink) -> Unit
): Boolean = loadExtractor(url, null, subtitleCallback, callback)

@Throws(CancellationException::class)
suspend fun loadExtractor(
    url: String,
    referer: String? = null,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (ExtractorLink) -> Unit
): Boolean {
    coroutineScope { ensureActive() }
    val trimmedUrl = url.trim()
    if (!MediaDomainUtils.isSafeHttpUrl(trimmedUrl)) return false

    // 1. Direct media link shortcut (.m3u8, .mpd, .mp4, .mkv, .webm)
    val directKind = MediaDomainUtils.classifyStreamContainer(trimmedUrl)
    if (directKind == StreamContainer.HLS || directKind == StreamContainer.DASH || directKind == StreamContainer.MP4) {
        callback(
            newExtractorLink(
                source = "Direct",
                name = "Direct Stream",
                url = trimmedUrl,
                type = when (directKind) {
                    StreamContainer.HLS -> ExtractorLinkType.M3U8
                    StreamContainer.DASH -> ExtractorLinkType.DASH
                    else -> ExtractorLinkType.VIDEO
                }
            ) {
                this.referer = referer.orEmpty()
            }
        )
        return true
    }

    // 2. Try registered plugin ExtractorApi instances (newest first)
    val compareUrl = trimmedUrl.lowercase().replace(schemaStripRegex, "")
    val snapshot = extractorApis.withLock { it.toList() }
    var extracted = false
    for (index in snapshot.lastIndex downTo 0) {
        val extractor = snapshot[index]
        val base = extractor.mainUrl.lowercase().replace(schemaStripRegex, "")
        if (base.isNotBlank() && compareUrl.startsWith(base)) {
            try {
                extractor.getSafeUrl(trimmedUrl, referer, subtitleCallback) { link ->
                    extracted = true
                    callback(link)
                }
                if (extracted) return true
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                logError(t)
            }
        }
    }

    // 3. Built-in generic HTML5 <video>/<source> and embedded direct media fallback
    return runCatching {
        val headers = if (!referer.isNullOrBlank()) mapOf("Referer" to referer) else emptyMap()
        val resp = app.get(trimmedUrl, headers = headers, referer = referer, timeout = 15L)
        if (!resp.isSuccessful) return@runCatching false
        val contentType = resp.headers["Content-Type"].orEmpty()
        val container = MediaDomainUtils.classifyStreamContainer(resp.url, contentType)
        if (container == StreamContainer.HLS || container == StreamContainer.DASH || container == StreamContainer.MP4) {
            callback(
                newExtractorLink(
                    source = "Direct",
                    name = "Direct Stream",
                    url = resp.url
                ) {
                    this.referer = referer ?: trimmedUrl
                }
            )
            return@runCatching true
        }
        var foundAny = false
        val doc = resp.document
        doc.select("video source[src], video[src]").forEach { el ->
            val src = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(el.attr("src"), resp.url)
            if (MediaDomainUtils.isSafeHttpUrl(src)) {
                foundAny = true
                callback(
                    newExtractorLink("HTML5", "Direct Video", src) {
                        this.referer = trimmedUrl
                    }
                )
            }
        }
        if (!foundAny) {
            directMediaUrlRegex.findAll(resp.text).take(4).forEach { m ->
                val foundUrl = m.groupValues[1]
                if (MediaDomainUtils.isSafeHttpUrl(foundUrl)) {
                    foundAny = true
                    callback(
                        newExtractorLink("Embedded", "Extracted Stream", foundUrl) {
                            this.referer = trimmedUrl
                        }
                    )
                }
            }
        }
        foundAny
    }.getOrDefault(false)
}
