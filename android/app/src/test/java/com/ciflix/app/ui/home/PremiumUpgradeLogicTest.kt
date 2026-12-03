package com.ciflix.app.ui.home

import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.util.SectionTitleSanitizer
import com.ciflix.app.ui.search.SearchQueryMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumUpgradeLogicTest {

    private fun makeMedia(
        id: String,
        title: String,
        originalTitle: String? = null,
        type: MediaType = MediaType.MOVIE,
        rating: Double? = null,
        genres: List<String> = emptyList()
    ) = MediaItem(
        id = id,
        sourceId = id,
        pluginId = "cs_test",
        pluginName = "TestSource",
        protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
        type = type,
        title = title,
        originalTitle = originalTitle,
        posterUrl = "https://img.example.org/$id.jpg",
        rating = rating,
        genres = genres
    )

    @Test
    fun `home rail previews cap at 18 while fullSectionsById preserves all catalog items`() {
        val movies = (1..28).map { idx ->
            makeMedia(
                id = "m$idx",
                title = "فيلم رقم $idx",
                type = MediaType.MOVIE,
                rating = 7.0 + (idx % 3),
                genres = listOf("أكشن")
            )
        }
        val rawSection = HomeCatalogSection(
            id = "raw_movies_sec",
            title = "الأفلام",
            pluginId = "cs_test",
            pluginName = "TestSource",
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            items = movies
        )

        val organized = HomeCatalogOrganizer.organize(
            rawSections = listOf(rawSection),
            history = emptyList(),
            favorites = emptyList(),
            quickFilter = HomeQuickFilter.ALL,
            selectedGenre = null
        )

        val previewMovies = organized.curatedSections.first { it.id == "curated_latest_movies" }
        val fullMovies = organized.fullSectionsById.getValue("curated_latest_movies")
        assertEquals(18, previewMovies.items.size)
        assertEquals(28, fullMovies.items.size)
        assertEquals(28, previewMovies.totalCount)

        val previewPluginSec = organized.pluginSections.first { it.id == "raw_movies_sec" }
        val fullPluginSec = organized.fullSectionsById.getValue("raw_movies_sec")
        assertEquals(18, previewPluginSec.items.size)
        assertEquals(28, fullPluginSec.items.size)

        val topRated = organized.fullSectionsById["curated_top_rated"]
        assertTrue(topRated != null && topRated.items.size == 28)
    }

    @Test
    fun `search normalizer unifies arabic hamza ta marbuta diacritics and whitespace`() {
        assertEquals(
            "المدرسه احمد الياباني",
            SearchQueryMatcher.normalizeForSearch("  المَدرَسَةُ   أَحْمَدُ  الياباني  ")
        )
        assertEquals(
            "inception 2010",
            SearchQueryMatcher.normalizeForSearch("  INCEPTION   2010 ")
        )
    }

    @Test
    fun `search filterAndRank prioritizes exact matches and deduplicates items`() {
        val exact = makeMedia("1", "الاختيار", "Al Ikhtiyar", MediaType.SERIES, rating = 8.9)
        val duplicate = makeMedia("1", "الاختيار", "Al Ikhtiyar", MediaType.SERIES, rating = 8.9)
        val partial = makeMedia("2", "طريق الاختيار الصعب", null, MediaType.MOVIE, rating = 7.5)
        val unrelated = makeMedia("3", "فيلم كوميدي", null, MediaType.MOVIE, rating = 9.0)

        val ranked = SearchQueryMatcher.filterAndRank(
            items = listOf(partial, unrelated, duplicate, exact),
            query = "  الاختيار  "
        )

        assertEquals(2, ranked.size)
        assertEquals("1", ranked[0].id)
        assertEquals("2", ranked[1].id)
    }

    @Test
    fun `real suggestions build strictly from history and real catalog with no mock entries`() {
        val catalog = listOf(
            makeMedia("1", "Avatar Way of Water", genres = listOf("خيال علمي")),
            makeMedia("2", "Avengers Endgame", genres = listOf("أكشن"))
        )
        val history = listOf("Avicii Story")

        val liveSuggestions = SearchQueryMatcher.buildRealSuggestions(
            query = "av",
            cachedItems = catalog,
            history = history,
            limit = 5
        )
        assertTrue(liveSuggestions.contains("Avicii Story"))
        assertTrue(liveSuggestions.contains("Avatar Way of Water"))
        assertTrue(liveSuggestions.contains("Avengers Endgame"))
        assertFalse(liveSuggestions.contains("خيال علمي"))
    }

    @Test
    fun `section title sanitizer removes plugin names across dashes brackets and prefixes without touching clean titles`() {
        val plugin = "Shabakaty Cinemana"
        assertEquals(
            "الأفلام المميزة",
            SectionTitleSanitizer.cleanSectionTitle("الأفلام المميزة – Shabakaty Cinemana", plugin)
        )
        assertEquals(
            "المسلسلات المميزة",
            SectionTitleSanitizer.cleanSectionTitle("المسلسلات المميزة — Shabakaty Cinemana", plugin)
        )
        assertEquals(
            "عالم الشعودة 4K",
            SectionTitleSanitizer.cleanSectionTitle("عالم الشعودة 4K – Shabakaty Cinemana", plugin)
        )
        assertEquals(
            "Trending Movies",
            SectionTitleSanitizer.cleanSectionTitle("Trending Movies - shabakaty-cinemana", plugin)
        )
        assertEquals(
            "مسلسلات أنمي",
            SectionTitleSanitizer.cleanSectionTitle("مسلسلات أنمي (Cinemana)", plugin)
        )
        assertEquals(
            "Top Series",
            SectionTitleSanitizer.cleanSectionTitle("Shabakaty Cinemana: Top Series", plugin)
        )
        assertEquals(
            "أفلام أكشن - 2025",
            SectionTitleSanitizer.cleanSectionTitle("أفلام أكشن - 2025", plugin)
        )
        assertEquals(
            "Sci-Fi & Fantasy",
            SectionTitleSanitizer.cleanSectionTitle("Sci-Fi & Fantasy", plugin)
        )
        assertEquals(
            "أحدث الإضافات",
            SectionTitleSanitizer.cleanSectionTitle("Shabakaty Cinemana", plugin)
        )
    }

    @Test
    fun `home catalog organizer strips plugin name from visible section title while keeping internal plugin metadata`() {
        val items = listOf(makeMedia("1", "فيلم مميز", type = MediaType.MOVIE))
        val rawSection = HomeCatalogSection(
            id = "sec_cinemana_featured",
            title = "الأفلام المميزة – Shabakaty Cinemana",
            pluginId = "cs_cinemana",
            pluginName = "Shabakaty Cinemana",
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            items = items
        )

        val organized = HomeCatalogOrganizer.organize(
            rawSections = listOf(rawSection),
            history = emptyList(),
            favorites = emptyList(),
            quickFilter = HomeQuickFilter.ALL,
            selectedGenre = null
        )

        val visibleSection = organized.pluginSections.first()
        val fullSection = organized.fullSectionsById.getValue("sec_cinemana_featured")
        assertEquals("الأفلام المميزة", visibleSection.title)
        assertEquals("الأفلام المميزة", fullSection.title)
        assertEquals("cs_cinemana", visibleSection.pluginId)
        assertEquals("Shabakaty Cinemana", visibleSection.pluginName)
    }
}
