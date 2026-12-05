package com.ciflix.app.domain

import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.util.MediaDomainUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDomainUtilsTest {

    @Test
    fun `isSafeHttpUrl allows only http and https with valid host`() {
        assertTrue(MediaDomainUtils.isSafeHttpUrl("https://example.com/manifest.json"))
        assertTrue(MediaDomainUtils.isSafeHttpUrl("http://192.168.1.50:8080/addon.json"))

        assertFalse(MediaDomainUtils.isSafeHttpUrl(""))
        assertFalse(MediaDomainUtils.isSafeHttpUrl("   "))
        assertFalse(MediaDomainUtils.isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(MediaDomainUtils.isSafeHttpUrl("data:text/html,<script>"))
        assertFalse(MediaDomainUtils.isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(MediaDomainUtils.isSafeHttpUrl("vbscript:msgbox(1)"))
        assertFalse(MediaDomainUtils.isSafeHttpUrl("https:///missing-host"))
    }

    @Test
    fun `resolveRelativeOrAbsoluteUrl resolves relative and protocol-relative paths safely`() {
        assertEquals(
            "https://cdn.example.org/hls/master.m3u8",
            MediaDomainUtils.resolveRelativeOrAbsoluteUrl("//cdn.example.org/hls/master.m3u8", "https://api.example.org")
        )
        assertEquals(
            "https://api.example.org/stream/movie/1.json",
            MediaDomainUtils.resolveRelativeOrAbsoluteUrl("/stream/movie/1.json", "https://api.example.org/v1/manifest.json")
        )
        assertEquals(
            "https://api.example.org/catalog/movies.json",
            MediaDomainUtils.resolveRelativeOrAbsoluteUrl("catalog/movies.json", "https://api.example.org/")
        )
        assertEquals(
            "",
            MediaDomainUtils.resolveRelativeOrAbsoluteUrl("javascript:void(0)", "https://api.example.org")
        )
    }

    @Test
    fun `classifyStreamContainer detects HLS DASH MP4 and rejects HTML`() {
        assertEquals(
            StreamContainer.HLS,
            MediaDomainUtils.classifyStreamContainer("https://cdn.example.com/live/index.m3u8?token=abc")
        )
        assertEquals(
            StreamContainer.DASH,
            MediaDomainUtils.classifyStreamContainer("https://cdn.example.com/video/manifest.mpd")
        )
        assertEquals(
            StreamContainer.MP4,
            MediaDomainUtils.classifyStreamContainer("https://cdn.example.com/film/1080p.mp4")
        )
        assertEquals(
            StreamContainer.HTML_REJECTED,
            MediaDomainUtils.classifyStreamContainer("https://cdn.example.com/embed/123", "text/html; charset=utf-8")
        )
        assertEquals(
            StreamContainer.UNKNOWN,
            MediaDomainUtils.classifyStreamContainer("https://cdn.example.com/resolve/98765")
        )
    }

    @Test
    fun `isHtmlResponse catches HTML pages masquerading as streams`() {
        assertTrue(MediaDomainUtils.isHtmlResponse(contentType = "text/html"))
        assertTrue(MediaDomainUtils.isHtmlResponse(bodySnippet = "  <!DOCTYPE html><html><body>Blocked</body></html>"))
        assertTrue(MediaDomainUtils.isHtmlResponse(bodySnippet = "<html><head><title>403</title></head></html>"))
        assertFalse(MediaDomainUtils.isHtmlResponse(contentType = "application/vnd.apple.mpegurl", bodySnippet = "#EXTM3U"))
    }

    @Test
    fun `redactSensitiveData masks tokens passwords and auth headers`() {
        val raw = "GET https://api.example.com/play?token=secret123&key=mykey Authorization: Bearer abc.def.ghi"
        val sanitized = MediaDomainUtils.redactSensitiveData(raw)
        assertFalse(sanitized.contains("secret123"))
        assertFalse(sanitized.contains("mykey"))
        assertFalse(sanitized.contains("abc.def.ghi"))
        assertTrue(sanitized.contains("token=[REDACTED]"))
        assertTrue(sanitized.contains("key=[REDACTED]"))
        assertTrue(sanitized.contains("Authorization: [REDACTED]"))
    }

    @Test
    fun `extractRealQualityTags returns only tags explicitly present in real metadata`() {
        assertEquals(
            listOf("4K UHD", "HDR", "Dolby Atmos"),
            MediaDomainUtils.extractRealQualityTags("Oppenheimer 2160p HDR Dolby Atmos")
        )
        assertEquals(
            listOf("4K"),
            MediaDomainUtils.extractRealQualityTags("FourK", null)
        )
        assertEquals(
            emptyList<String>(),
            MediaDomainUtils.extractRealQualityTags("1080p BluRay WEB-DL", "")
        )
        assertEquals(
            emptyList<String>(),
            MediaDomainUtils.extractRealQualityTags(null, "   ")
        )
        assertTrue(MediaDomainUtils.has4kQuality(listOf("4K UHD", "HDR")))
        assertTrue(MediaDomainUtils.has4kQuality(listOf("4K")))
        assertFalse(MediaDomainUtils.has4kQuality(listOf("HDR")))
        assertFalse(MediaDomainUtils.has4kQuality(emptyList()))
    }
}
