package com.ciflix.app.ui.search

import com.ciflix.app.domain.model.MediaItem
import java.util.Locale

object SearchQueryMatcher {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalizeForSearch(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        val noDiacritics = input.replace(DIACRITICS_REGEX, "")
        for (ch in noDiacritics) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
            .trim()
            .replace(MULTI_SPACE_REGEX, " ")
            .lowercase(Locale.ROOT)
    }

    fun scoreSearchMatch(item: MediaItem, normalizedQuery: String): Int {
        if (normalizedQuery.isBlank()) return 0
        val tokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return 0

        val titleNorm = normalizeForSearch(item.title)
        val origNorm = normalizeForSearch(item.originalTitle.orEmpty())
        val genresNorm = item.genres.map(::normalizeForSearch).filter { it.isNotEmpty() }
        val peopleNorm = (item.cast.map { it.name } + item.directors + item.writers)
            .map(::normalizeForSearch)
            .filter { it.isNotEmpty() }
        val extraNorm = normalizeForSearch(
            listOfNotNull(item.country, item.year?.toString(), item.pluginName).joinToString(" ")
        )

        var score = 0
        if (titleNorm == normalizedQuery || (origNorm.isNotEmpty() && origNorm == normalizedQuery)) {
            score += 1000
        } else if (titleNorm.startsWith(normalizedQuery) || (origNorm.isNotEmpty() && origNorm.startsWith(normalizedQuery))) {
            score += 650
        } else if (titleNorm.contains(normalizedQuery) || (origNorm.isNotEmpty() && origNorm.contains(normalizedQuery))) {
            score += 420
        }

        if (tokens.size > 1) {
            val allInTitle = tokens.all { t -> titleNorm.contains(t) || origNorm.contains(t) }
            if (allInTitle) score += 260
        }

        val combinedSearchable = buildString {
            append(titleNorm).append(' ')
            if (origNorm.isNotEmpty()) append(origNorm).append(' ')
            genresNorm.forEach { append(it).append(' ') }
            peopleNorm.forEach { append(it).append(' ') }
            append(extraNorm)
        }

        if (genresNorm.any { it.contains(normalizedQuery) } || peopleNorm.any { it.contains(normalizedQuery) }) {
            score += 180
        }

        if (score == 0) {
            val matchedTokens = tokens.count { combinedSearchable.contains(it) }
            if (matchedTokens == tokens.size) {
                score += 140
            } else if (tokens.size == 1 && combinedSearchable.contains(tokens.first())) {
                score += 90
            }
        }

        if (score == 0) return 0

        val ratingBonus = ((item.rating ?: 0.0) * 2.0).toInt().coerceAtLeast(0)
        val posterBonus = if (!item.posterUrl.isNullOrBlank()) 5 else 0
        return score + ratingBonus + posterBonus
    }

    fun filterAndRank(items: List<MediaItem>, query: String): List<MediaItem> {
        val norm = normalizeForSearch(query)
        if (norm.isEmpty()) return emptyList()
        return items
            .asSequence()
            .distinctBy { "${it.pluginId}::${it.id}" }
            .mapNotNull { item ->
                val s = scoreSearchMatch(item, norm)
                if (s > 0) item to s else null
            }
            .sortedWith(
                compareByDescending<Pair<MediaItem, Int>> { it.second }
                    .thenByDescending { it.first.rating ?: 0.0 }
            )
            .map { it.first }
            .toList()
    }

    fun buildRealSuggestions(
        query: String,
        cachedItems: List<MediaItem>,
        history: List<String>,
        limit: Int = 8
    ): List<String> {
        val normQuery = normalizeForSearch(query)
        val seenNorm = hashSetOf<String>()
        val result = mutableListOf<String>()

        fun addCandidate(raw: String) {
            val clean = raw.trim().replace(MULTI_SPACE_REGEX, " ")
            if (clean.length < 2) return
            val norm = normalizeForSearch(clean)
            if (norm.isEmpty() || !seenNorm.add(norm)) return
            result.add(clean)
        }

        if (normQuery.isEmpty()) {
            // Popular real genres then high-rated real titles from cached plugins
            cachedItems
                .flatMap { it.genres }
                .groupingBy { it.trim() }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }
                .filter { g -> history.none { normalizeForSearch(it) == normalizeForSearch(g) } }
                .forEach { if (result.size < limit / 2) addCandidate(it) }

            cachedItems
                .sortedByDescending { it.rating ?: 0.0 }
                .forEach { item ->
                    if (result.size >= limit) return@forEach
                    addCandidate(item.title)
                }
            return result.take(limit)
        }

        val prefixMatches = mutableListOf<String>()
        val containsMatches = mutableListOf<String>()

        history.forEach { h ->
            val nh = normalizeForSearch(h)
            when {
                nh == normQuery -> Unit
                nh.startsWith(normQuery) -> prefixMatches.add(h)
                nh.contains(normQuery) -> containsMatches.add(h)
            }
        }

        val titlePool = cachedItems
            .asSequence()
            .flatMap { item ->
                sequenceOf(item.title, item.originalTitle.orEmpty())
            }
            .filter { it.isNotBlank() }

        for (title in titlePool) {
            val nt = normalizeForSearch(title)
            if (nt == normQuery) continue
            if (nt.startsWith(normQuery)) {
                prefixMatches.add(title)
            } else if (nt.contains(normQuery)) {
                containsMatches.add(title)
            }
            if (prefixMatches.size + containsMatches.size >= limit * 3) break
        }

        prefixMatches.forEach { if (result.size < limit) addCandidate(it) }
        containsMatches.forEach { if (result.size < limit) addCandidate(it) }
        return result.take(limit)
    }
}
