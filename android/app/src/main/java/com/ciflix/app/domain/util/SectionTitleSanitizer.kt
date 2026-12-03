package com.ciflix.app.domain.util

import java.util.Locale

object SectionTitleSanitizer {

    private val GENERIC_PROTECTED_TOKENS = setOf(
        "movie", "movies", "series", "show", "shows", "tv", "anime", "film", "films",
        "top", "best", "new", "latest", "popular", "trending", "featured", "hot",
        "action", "drama", "comedy", "horror", "romance", "arabic", "english", "vip",
        "4k", "hd", "fhd", "uhd", "web", "rip", "app", "source", "plugin", "addon",
        "media", "video", "videos", "stream", "streaming", "catalog", "all",
        "أفلام", "افلام", "مسلسلات", "أنمي", "انمي", "مميزة", "المميزة", "أحدث", "احدث",
        "الأكثر", "الاكثر", "مشاهدة", "تقييماً", "تقييما", "جديد", "مترجم", "مدبلج",
        "عربي", "عربية", "أجنبية", "اجنبية", "مصادر", "متصلة", "السجل", "الحلقات",
        "مقترح", "المقترحات", "مختارات"
    )

    private val SEPARATOR_CHARS = charArrayOf('—', '–', '-', '|', '•', '·', ':', '/')
    private val BRACKET_TAG_REGEX = Regex("""(?:\(([^()]{2,80})\)|\[([^\[\]]{2,80})]|«([^«»]{2,80})»|【([^【】]{2,80})】)""")
    private val HANGING_EDGE_SEPARATORS = Regex("""^[\s—–\-|•·:/]+|[\s—–\-|•·:/]+$""")
    private val MULTI_SPACE = Regex("""\s+""")

    fun cleanSectionTitle(
        rawTitle: String,
        pluginName: String,
        extraAliases: Collection<String> = emptyList(),
        fallbackTitle: String = "أحدث الإضافات"
    ): String {
        val initial = rawTitle.trim()
        if (initial.isEmpty()) return fallbackTitle

        val compactCandidates = buildCompactCandidates(pluginName, extraAliases)
        if (compactCandidates.isEmpty()) {
            return initial.replace(MULTI_SPACE, " ")
        }

        var working = initial

        // 1. Strip parenthesized / bracketed plugin tags like "(Shabakaty Cinemana)" or "[Cinemana]"
        working = BRACKET_TAG_REGEX.replace(working) { match ->
            val inner = match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }.orEmpty()
            val innerCompact = compactAlnum(inner)
            if (innerCompact.isNotEmpty() && innerCompact in compactCandidates) "" else match.value
        }.replace(HANGING_EDGE_SEPARATORS, "")

        // 2. Iteratively peel trailing or leading segments separated by —, –, -, |, •, ·, :, /
        var changed = true
        while (changed && working.isNotEmpty()) {
            changed = false

            // Check trailing segment first (e.g. "الأفلام المميزة – Shabakaty Cinemana")
            val lastSepRange = findEdgeSeparator(working, fromEnd = true)
            if (lastSepRange != null) {
                val tail = working.substring(lastSepRange.last + 1).trim()
                val tailCompact = compactAlnum(tail)
                if (tailCompact.isNotEmpty() && tailCompact in compactCandidates) {
                    working = working.substring(0, lastSepRange.first).replace(HANGING_EDGE_SEPARATORS, "")
                    changed = true
                    continue
                }
            }

            // Check leading segment (e.g. "Shabakaty Cinemana: الأفلام المميزة")
            val firstSepRange = findEdgeSeparator(working, fromEnd = false)
            if (firstSepRange != null) {
                val head = working.substring(0, firstSepRange.first).trim()
                val headCompact = compactAlnum(head)
                if (headCompact.isNotEmpty() && headCompact in compactCandidates) {
                    working = working.substring(firstSepRange.last + 1).replace(HANGING_EDGE_SEPARATORS, "")
                    changed = true
                }
            }
        }

        // 3. Remove standalone full pluginName occurrences even without separators (e.g. "الأفلام المميزة Shabakaty Cinemana")
        val fullNameRegexes = buildFullNamePatterns(pluginName, extraAliases)
        for (pattern in fullNameRegexes) {
            working = pattern.replace(working, " ")
        }

        working = working
            .replace(Regex("""\s*[—–|•·]+\s*[—–|•·]+\s*"""), " — ")
            .replace(HANGING_EDGE_SEPARATORS, "")
            .replace(MULTI_SPACE, " ")
            .trim()

        // 4. If removing the plugin name left nothing (e.g., title itself was just the plugin name)
        if (working.isEmpty() || compactAlnum(working) in compactCandidates) {
            return fallbackTitle
        }

        return working
    }

    private fun buildCompactCandidates(
        pluginName: String,
        extraAliases: Collection<String>
    ): Set<String> {
        val out = linkedSetOf<String>()

        fun addIfSafe(raw: String, allowShort: Boolean = false) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return
            val lower = trimmed.lowercase(Locale.ROOT)
            if (lower in GENERIC_PROTECTED_TOKENS) return
            val compact = compactAlnum(trimmed)
            if (compact.length < if (allowShort) 3 else 4) return
            if (compact in GENERIC_PROTECTED_TOKENS) return
            out.add(compact)
        }

        addIfSafe(pluginName, allowShort = true)
        pluginName
            .split(Regex("""[\s_\-./:|•·]+"""))
            .filter { it.length >= 4 }
            .forEach { token -> addIfSafe(token) }

        extraAliases.forEach { alias ->
            val clean = alias.trim()
            addIfSafe(clean)
            if (clean.startsWith("cs_", ignoreCase = true)) {
                addIfSafe(clean.drop(3))
            } else if (clean.startsWith("src_", ignoreCase = true)) {
                val suffix = clean.drop(4)
                val isHexHash = suffix.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
                if (!isHexHash) addIfSafe(suffix)
            }
        }

        return out
    }

    private fun buildFullNamePatterns(
        pluginName: String,
        extraAliases: Collection<String>
    ): List<Regex> {
        val candidates = (listOf(pluginName) + extraAliases)
            .map { it.trim() }
            .filter { candidate ->
                val compact = compactAlnum(candidate)
                compact.length >= 5 &&
                    candidate.lowercase(Locale.ROOT) !in GENERIC_PROTECTED_TOKENS &&
                    !candidate.startsWith("src_", ignoreCase = true)
            }
            .distinctBy { compactAlnum(it) }

        return candidates.map { raw ->
            val parts = raw.split(Regex("""[\s_\-]+""")).filter { it.isNotEmpty() }
            val flexibleJoin = parts.joinToString("""[\s_\-]*""") { Regex.escape(it) }
            Regex("""(?i)(?<![\p{L}\p{N}])$flexibleJoin(?![\p{L}\p{N}])""")
        }
    }

    private fun findEdgeSeparator(text: String, fromEnd: Boolean): IntRange? {
        val indices = if (fromEnd) text.indices.reversed() else text.indices
        for (i in indices) {
            val ch = text[i]
            if (ch !in SEPARATOR_CHARS) continue

            var start = i
            var end = i
            while (start > 0 && (text[start - 1] in SEPARATOR_CHARS || text[start - 1].isWhitespace())) {
                start--
            }
            while (end < text.lastIndex && (text[end + 1] in SEPARATOR_CHARS || text[end + 1].isWhitespace())) {
                end++
            }
            return start..end
        }
        return null
    }

    private fun compactAlnum(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch.isLetterOrDigit()) {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }
}
