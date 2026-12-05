package com.ciflix.app.domain.util

import com.ciflix.app.domain.model.StreamContainer
import java.net.URI

object MediaDomainUtils {

    fun isSafeHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("vbscript:") || lower.startsWith("file:")) {
            return false
        }
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun resolveRelativeOrAbsoluteUrl(rawEndpoint: String, baseUrl: String): String {
        val trimmed = rawEndpoint.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("vbscript:")) {
            return ""
        }
        if (trimmed.startsWith("//")) return "https:$trimmed"
        if (lower.startsWith("http://") || lower.startsWith("https://")) return trimmed
        if (baseUrl.isBlank()) return trimmed
        val cleanBase = baseUrl.trimEnd('/')
        if (trimmed.startsWith("/")) {
            return try {
                val u = URI(cleanBase)
                if (!u.scheme.isNullOrBlank() && !u.authority.isNullOrBlank()) {
                    "${u.scheme}://${u.authority}$trimmed"
                } else {
                    "$cleanBase$trimmed"
                }
            } catch (_: Exception) {
                "$cleanBase$trimmed"
            }
        }
        return "$cleanBase/${trimmed.trimStart('/')}"
    }

    fun classifyStreamContainer(url: String, contentType: String = ""): StreamContainer {
        val ct = contentType.lowercase()
        val cleanUrl = url.substringBefore('?').lowercase()

        if (ct.contains("text/html") || ct.contains("application/xhtml+xml")) {
            return StreamContainer.HTML_REJECTED
        }
        if (cleanUrl.endsWith(".m3u8") || ct.contains("application/vnd.apple.mpegurl") || ct.contains("application/x-mpegurl")) {
            return StreamContainer.HLS
        }
        if (cleanUrl.endsWith(".mpd") || ct.contains("application/dash+xml")) {
            return StreamContainer.DASH
        }
        if (cleanUrl.endsWith(".mp4") || cleanUrl.endsWith(".webm") || cleanUrl.endsWith(".mkv") ||
            ct.contains("video/mp4") || ct.contains("video/webm") || ct.contains("video/x-matroska")
        ) {
            return StreamContainer.MP4
        }
        return StreamContainer.UNKNOWN
    }

    fun isHtmlResponse(contentType: String = "", bodySnippet: String = ""): Boolean {
        val ct = contentType.lowercase()
        if (ct.contains("text/html") || ct.contains("application/xhtml+xml")) {
            return true
        }
        val snippet = bodySnippet.trimStart().take(200).lowercase()
        return snippet.startsWith("<!doctype html") ||
            snippet.startsWith("<html") ||
            snippet.contains("<head>")
    }

    fun redactSensitiveData(input: String): String {
        return input
            .replace(Regex("(password|pass|token|auth|cookie|key)=([^&\\s]+)", RegexOption.IGNORE_CASE), "$1=[REDACTED]")
            .replace(Regex("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
            .replace(Regex("(Cookie|Authorization|X-Auth-Token)\\s*:\\s*[^\\r\\n]+", RegexOption.IGNORE_CASE), "$1: [REDACTED]")
    }

    fun extractRealQualityTags(vararg rawSources: String?): List<String> {
        val combined = rawSources
            .filterNotNull()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (combined.isEmpty()) return emptyList()

        val tags = linkedSetOf<String>()
        val hasUhd = Regex("\\b(4K\\s*UHD|UHD|2160p)\\b", RegexOption.IGNORE_CASE).containsMatchIn(combined)
        val has4k = Regex("(\\b4K\\b|FourK)", RegexOption.IGNORE_CASE).containsMatchIn(combined)
        when {
            hasUhd -> tags.add("4K UHD")
            has4k -> tags.add("4K")
        }
        if (Regex("\\b(HDR10\\+?|HDR|Dolby\\s*Vision)\\b", RegexOption.IGNORE_CASE).containsMatchIn(combined)) {
            tags.add("HDR")
        }
        if (Regex("\\b(Dolby\\s*Atmos|Atmos)\\b", RegexOption.IGNORE_CASE).containsMatchIn(combined)) {
            tags.add("Dolby Atmos")
        }
        return tags.toList()
    }

    fun has4kQuality(qualityTags: List<String>): Boolean =
        qualityTags.any { it.contains("4K", ignoreCase = true) || it.contains("UHD", ignoreCase = true) }
}
