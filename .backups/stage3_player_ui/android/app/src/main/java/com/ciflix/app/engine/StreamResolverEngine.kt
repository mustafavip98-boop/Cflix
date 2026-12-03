package com.ciflix.app.engine

import com.ciflix.app.domain.model.EpisodeItem
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.model.StreamSource
import com.ciflix.app.domain.model.SubtitleTrack
import com.ciflix.app.domain.util.MediaDomainUtils
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

data class ResolvedPlaybackSources(
    val streams: List<StreamSource>,
    val subtitles: List<SubtitleTrack>,
    val failureReason: String? = null
)

@Singleton
class StreamResolverEngine @Inject constructor(
    private val cloudStreamEngine: CloudStreamProtocolEngine,
    private val nuvioAndJsonEngines: NuvioAndJsonEngines,
    private val okHttpClient: OkHttpClient
) {
    suspend fun resolvePlayableSources(
        item: MediaItem,
        episode: EpisodeItem?,
        enabledNuvioAndJsonPlugins: List<PluginSource>
    ): ResolvedPlaybackSources = withContext(Dispatchers.IO) {
        when (item.protocol) {
            ProtocolKind.CLOUDSTREAM_REPOSITORY -> resolveFromCloudStream(item, episode)
            ProtocolKind.NUVIO_ADDON, ProtocolKind.JSON_SOURCE, ProtocolKind.NUVIO_REPOSITORY -> {
                resolveFromNuvioOrJson(item, episode, enabledNuvioAndJsonPlugins)
            }
        }
    }

    private suspend fun resolveFromCloudStream(
        item: MediaItem,
        episode: EpisodeItem?
    ): ResolvedPlaybackSources {
        val targetData = episode?.data ?: item.sourceData
        if (targetData.isBlank()) {
            return ResolvedPlaybackSources(
                emptyList(),
                emptyList(),
                "لا يحتوي هذا العمل على معرّف تشغيل صالح لتمريره إلى الإضافة."
            )
        }

        val batch = runCatching {
            cloudStreamEngine.extractStreams(item.pluginId, targetData, item.apiName)
        }.getOrElse { err ->
            return ResolvedPlaybackSources(
                emptyList(),
                emptyList(),
                "تعذر استخراج الروابط من الإضافة: ${MediaDomainUtils.redactSensitiveData(err.message ?: "خطأ غير معروف")}"
            )
        }

        val verifiedSubtitles = batch.subtitles.mapNotNull { sub ->
            if (!MediaDomainUtils.isSafeHttpUrl(sub.url)) return@mapNotNull null
            SubtitleTrack(
                id = "${sub.lang}_${sub.url.hashCode()}",
                url = sub.url,
                lang = sub.lang,
                label = sub.lang.ifBlank { "Subtitle" },
                headers = sub.headers.orEmpty()
            )
        }

        val validStreams = mutableListOf<StreamSource>()
        var rejectedHtmlCount = 0

        for (link in batch.links) {
            if (!MediaDomainUtils.isSafeHttpUrl(link.url)) continue
            if (link.type == ExtractorLinkType.TORRENT || link.type == ExtractorLinkType.MAGNET) continue

            val initialContainer = when (link.type) {
                ExtractorLinkType.M3U8 -> StreamContainer.HLS
                ExtractorLinkType.DASH -> StreamContainer.DASH
                ExtractorLinkType.VIDEO -> MediaDomainUtils.classifyStreamContainer(link.url).let {
                    if (it == StreamContainer.UNKNOWN) StreamContainer.MP4 else it
                }
                else -> MediaDomainUtils.classifyStreamContainer(link.url)
            }

            if (initialContainer == StreamContainer.HTML_REJECTED) {
                rejectedHtmlCount++
                continue
            }

            val headers = link.getAllHeaders()
            val probe = if (initialContainer == StreamContainer.UNKNOWN || link.type == ExtractorLinkType.VIDEO) {
                probeStreamEndpoint(link.url, headers)
            } else {
                StreamProbeResult(isHtml = false, detectedContainer = initialContainer, statusCode = null, contentType = link.type.getMimeType())
            }

            if (probe.isHtml) {
                rejectedHtmlCount++
                continue
            }

            val finalContainer = if (probe.detectedContainer != StreamContainer.UNKNOWN) {
                probe.detectedContainer
            } else {
                initialContainer
            }

            val qualityStr = Qualities.getStringByInt(link.quality).ifBlank { null }
            validStreams.add(
                StreamSource(
                    id = "${item.pluginId}_${link.source}_${link.url.hashCode()}",
                    pluginId = item.pluginId,
                    pluginName = link.source.ifBlank { item.pluginName },
                    protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
                    url = link.url,
                    title = link.name.ifBlank { link.source },
                    quality = qualityStr,
                    container = finalContainer,
                    headers = headers,
                    subtitles = verifiedSubtitles,
                    verified = probe.statusCode in 200..299 || finalContainer != StreamContainer.UNKNOWN,
                    verificationStatus = probe.statusCode,
                    contentType = probe.contentType
                )
            )
        }

        if (validStreams.isEmpty()) {
            val reason = when {
                rejectedHtmlCount > 0 -> "الروابط المُعادة من الإضافة هي صفحات HTML وليست ملفات فيديو أو بث مباشر."
                batch.callbackReportedSuccess -> "نفّذت الإضافة loadLinks لكنها لم تُنتج أي رابط بث مباشر قابل للتشغيل."
                else -> "لم يعثر المصدر على روابط تشغيل لهذا العمل."
            }
            return ResolvedPlaybackSources(emptyList(), verifiedSubtitles, reason)
        }

        val sorted = validStreams.sortedByDescending { parseQualityScore(it.quality) }
        return ResolvedPlaybackSources(sorted, verifiedSubtitles, null)
    }

    private suspend fun resolveFromNuvioOrJson(
        item: MediaItem,
        episode: EpisodeItem?,
        plugins: List<PluginSource>
    ): ResolvedPlaybackSources {
        val owner = plugins.firstOrNull { it.id == item.pluginId }
        val candidates = if (owner != null && !owner.isMetadataOnly && owner.supportsStream) {
            listOf(owner)
        } else {
            plugins.filter { it.enabled && !it.isMetadataOnly && it.supportsStream }
        }

        if (candidates.isEmpty()) {
            return ResolvedPlaybackSources(
                emptyList(),
                emptyList(),
                "المصدر الحالي للبيانات الوصفية فقط ولا تتوفر إضافات بث مفعّلة."
            )
        }

        val collected = mutableListOf<StreamSource>()
        for (p in candidates) {
            runCatching {
                nuvioAndJsonEngines.extractStreams(p, item, episode?.id)
            }.getOrNull()?.let { collected.addAll(it) }
        }

        val nonHtml = collected.filter {
            MediaDomainUtils.isSafeHttpUrl(it.url) && it.container != StreamContainer.HTML_REJECTED
        }
        val subs = nonHtml.flatMap { it.subtitles }.distinctBy { it.url }

        return if (nonHtml.isEmpty()) {
            ResolvedPlaybackSources(emptyList(), subs, "لم يتم العثور على روابط تشغيل حقيقية من مصادر Nuvio أو JSON.")
        } else {
            ResolvedPlaybackSources(nonHtml, subs, null)
        }
    }

    private data class StreamProbeResult(
        val isHtml: Boolean,
        val detectedContainer: StreamContainer,
        val statusCode: Int?,
        val contentType: String?
    )

    private fun probeStreamEndpoint(url: String, headers: Map<String, String>): StreamProbeResult {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .apply {
                    headers.forEach { (k, v) -> header(k, v) }
                    header("Range", "bytes=0-511")
                }
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty()
                val snippet = resp.body?.source()?.let { src ->
                    src.request(512L)
                    val buf = src.buffer
                    val count = minOf(512L, buf.size)
                    buf.clone().readByteArray(count).toString(Charsets.UTF_8)
                }.orEmpty()
                val isHtml = MediaDomainUtils.isHtmlResponse(ct, snippet)
                val container = if (isHtml) {
                    StreamContainer.HTML_REJECTED
                } else {
                    MediaDomainUtils.classifyStreamContainer(url, ct).let {
                        if (it == StreamContainer.UNKNOWN && snippet.trimStart().startsWith("#EXTM3U")) {
                            StreamContainer.HLS
                        } else {
                            it
                        }
                    }
                }
                StreamProbeResult(isHtml, container, resp.code, ct)
            }
        }.getOrElse {
            StreamProbeResult(false, MediaDomainUtils.classifyStreamContainer(url), null, null)
        }
    }

    private fun parseQualityScore(q: String?): Int {
        if (q.isNullOrBlank()) return 0
        if (q.equals("4K", ignoreCase = true)) return 2160
        return q.filter { it.isDigit() }.toIntOrNull() ?: 0
    }
}
