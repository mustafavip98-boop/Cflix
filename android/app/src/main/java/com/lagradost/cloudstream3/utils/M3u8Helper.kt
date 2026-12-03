package com.lagradost.cloudstream3.utils

import com.ciflix.app.domain.util.MediaDomainUtils
import com.lagradost.api.Log
import com.lagradost.cloudstream3.app

class M3u8Helper {
    companion object {
        suspend fun generateM3u8(
            source: String,
            streamUrl: String,
            referer: String,
            quality: Int? = null,
            headers: Map<String, String> = mapOf(),
            name: String = source
        ): List<ExtractorLink> {
            return M3u8Helper2.generateM3u8(source, streamUrl, referer, quality, headers, name)
        }
    }

    data class M3u8Stream(
        val streamUrl: String,
        val quality: Int? = null,
        val headers: Map<String, String> = mapOf()
    )

    suspend fun m3u8Generation(m3u8: M3u8Stream, returnThis: Boolean? = true): List<M3u8Stream> {
        return M3u8Helper2.m3u8Generation(m3u8, returnThis ?: true)
    }
}

object M3u8Helper2 {
    private const val TAG = "M3u8Helper"
    private val STREAM_INF_REGEX = Regex("""#EXT-X-STREAM-INF:([^\r\n]+)\r?\n([^\r\n#]+)""")
    private val RESOLUTION_REGEX = Regex("""RESOLUTION=\d+x(\d+)""")

    suspend fun generateM3u8(
        source: String,
        streamUrl: String,
        referer: String,
        quality: Int? = null,
        headers: Map<String, String> = mapOf(),
        name: String = source
    ): List<ExtractorLink> {
        return m3u8Generation(
            M3u8Helper.M3u8Stream(
                streamUrl = streamUrl,
                quality = quality,
                headers = headers
            ),
            returnThis = true
        ).map { stream ->
            newExtractorLink(
                source = source,
                name = name,
                url = stream.streamUrl,
                type = ExtractorLinkType.M3U8
            ) {
                this.referer = referer
                this.quality = stream.quality ?: Qualities.Unknown.value
                this.headers = stream.headers
            }
        }
    }

    suspend fun m3u8Generation(
        m3u8: M3u8Helper.M3u8Stream,
        returnThis: Boolean = true
    ): List<M3u8Helper.M3u8Stream> {
        if (!MediaDomainUtils.isSafeHttpUrl(m3u8.streamUrl)) return emptyList()
        val results = mutableListOf<M3u8Helper.M3u8Stream>()
        runCatching {
            val response = app.get(m3u8.streamUrl, headers = m3u8.headers, timeout = 15L)
            if (response.isSuccessful) {
                val text = response.text
                if (text.contains("#EXT-X-STREAM-INF")) {
                    STREAM_INF_REGEX.findAll(text).forEach { match ->
                        val attrs = match.groupValues[1]
                        val relOrAbs = match.groupValues[2].trim()
                        val resolvedUrl = MediaDomainUtils.resolveRelativeOrAbsoluteUrl(relOrAbs, m3u8.streamUrl)
                        if (MediaDomainUtils.isSafeHttpUrl(resolvedUrl)) {
                            val height = RESOLUTION_REGEX.find(attrs)?.groupValues?.getOrNull(1)?.toIntOrNull()
                            results.add(
                                M3u8Helper.M3u8Stream(
                                    streamUrl = resolvedUrl,
                                    quality = height ?: m3u8.quality,
                                    headers = m3u8.headers
                                )
                            )
                        }
                    }
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed expanding m3u8 variants: ${err.message}")
        }

        if (results.isEmpty() || returnThis) {
            if (results.none { it.streamUrl == m3u8.streamUrl }) {
                results.add(0, m3u8)
            }
        }
        return results
    }
}
