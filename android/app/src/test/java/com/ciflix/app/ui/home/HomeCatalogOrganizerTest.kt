package com.ciflix.app.ui.home

import com.ciflix.app.domain.model.HomeCatalogSection
import com.ciflix.app.domain.model.LibraryBookmarkItem
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.WatchHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCatalogOrganizerTest {

    private fun sampleItem(
        id: String,
        type: MediaType,
        rating: Double? = null,
        genres: List<String> = emptyList(),
        year: Int? = 2024
    ) = MediaItem(
        id = id,
        sourceId = id,
        pluginId = "cs_cinemana",
        pluginName = "Cinemana",
        protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
        type = type,
        title = "Title $id",
        posterUrl = "https://img.example.org/$id.jpg",
        rating = rating,
        genres = genres,
        year = year
    )

    @Test
    fun `empty catalog yields empty state with zero fabricated items`() {
        val organized = HomeCatalogOrganizer.organize(
            rawSections = emptyList(),
            history = emptyList(),
            favorites = emptyList(),
            quickFilter = HomeQuickFilter.ALL,
            selectedGenre = null
        )

        assertTrue(organized.heroItems.isEmpty())
        assertTrue(organized.curatedSections.isEmpty())
        assertTrue(organized.pluginSections.isEmpty())
        assertTrue(organized.continueWatching.isEmpty())
        assertTrue(organized.continueEpisodes.isEmpty())
        assertTrue(organized.availableGenres.isEmpty())
    }

    @Test
    fun `real catalog creates curated category rails, watched marks, and respects filters`() {
        val movie1 = sampleItem("m1", MediaType.MOVIE, rating = 8.9, genres = listOf("أكشن", "دراما"))
        val movie2 = sampleItem("m2", MediaType.MOVIE, rating = 7.5, genres = listOf("أكشن"))
        val series1 = sampleItem("s1", MediaType.SERIES, rating = 9.1, genres = listOf("دراما"))
        val anime1 = sampleItem("a1", MediaType.ANIME, rating = 8.4, genres = listOf("أنمي", "أكشن"))

        val sections = listOf(
            HomeCatalogSection(
                id = "sec_main",
                title = "المضاف حديثاً — Cinemana",
                pluginId = "cs_cinemana",
                pluginName = "Cinemana",
                protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
                items = listOf(movie1, movie2, series1, anime1)
            )
        )

        val history = listOf(
            WatchHistoryItem(
                mediaKey = "cs_cinemana::m1",
                mediaId = "cs_cinemana::m1",
                title = "Title m1",
                posterUrl = null,
                episodeId = null,
                season = null,
                episode = null,
                episodeTitle = null,
                positionMs = 95 * 60_000L,
                durationMs = 100 * 60_000L,
                updatedAtEpochMs = 1000L
            ),
            WatchHistoryItem(
                mediaKey = "cs_cinemana::s1::ep4",
                mediaId = "cs_cinemana::s1",
                title = "Title s1 - الحلقة 4",
                posterUrl = null,
                episodeId = "ep4",
                season = 1,
                episode = 4,
                episodeTitle = "الحلقة 4",
                positionMs = 20 * 60_000L,
                durationMs = 45 * 60_000L,
                updatedAtEpochMs = 2000L
            )
        )

        val favorites = listOf(
            LibraryBookmarkItem(
                mediaId = "cs_cinemana::m1",
                title = "Title m1",
                posterUrl = null,
                type = MediaType.MOVIE,
                isFavorite = true,
                isWatchLater = false
            )
        )

        val allOrganized = HomeCatalogOrganizer.organize(
            rawSections = sections,
            history = history,
            favorites = favorites,
            quickFilter = HomeQuickFilter.ALL,
            selectedGenre = null
        )

        assertEquals(4, allOrganized.heroItems.size)
        assertTrue(allOrganized.watchedMediaIds.contains("cs_cinemana::m1"))
        assertFalse(allOrganized.watchedMediaIds.contains("cs_cinemana::s1"))
        assertEquals(1, allOrganized.continueEpisodes.size)
        assertEquals("م1 ح4", allOrganized.continueEpisodes.first().episodeBadge)
        assertEquals(25, allOrganized.continueEpisodes.first().remainingMinutes)

        val curatedIds = allOrganized.curatedSections.map { it.id }.toSet()
        assertTrue(curatedIds.contains("curated_top_trending"))
        assertTrue(curatedIds.contains("curated_latest_movies"))
        assertTrue(curatedIds.contains("curated_latest_series"))
        assertTrue(curatedIds.contains("curated_anime"))
        assertTrue(allOrganized.availableGenres.contains("أكشن"))

        // Quick filter for ANIME keeps only ANIME items in plugin sections
        val animeOnly = HomeCatalogOrganizer.organize(
            rawSections = sections,
            history = history,
            favorites = favorites,
            quickFilter = HomeQuickFilter.ANIME,
            selectedGenre = null
        )
        assertEquals(1, animeOnly.pluginSections.first().items.size)
        assertEquals("a1", animeOnly.pluginSections.first().items.first().id)

        // Genre filter "دراما" returns m1 and s1
        val dramaOnly = HomeCatalogOrganizer.organize(
            rawSections = sections,
            history = history,
            favorites = favorites,
            quickFilter = HomeQuickFilter.ALL,
            selectedGenre = "دراما"
        )
        assertEquals(2, dramaOnly.pluginSections.first().items.size)
    }

    @Test
    fun `large catalog minimizes duplicate movies across home rails while keeping fullSectionsById complete`() {
        val movies = (1..24).map { idx ->
            sampleItem("m$idx", MediaType.MOVIE, rating = 9.0 - (idx * 0.1), genres = listOf("أكشن"))
        }
        val sections = listOf(
            HomeCatalogSection(
                id = "sec_popular",
                title = "Popular Movies",
                pluginId = "cs_cinemana",
                pluginName = "Cinemana",
                protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
                items = movies
            )
        )

        val organized = HomeCatalogOrganizer.organize(
            rawSections = sections,
            history = emptyList(),
            favorites = emptyList(),
            quickFilter = HomeQuickFilter.ALL,
            selectedGenre = null
        )

        val topTrending = organized.curatedSections.firstOrNull { it.id == "curated_top_trending" }
        val latestMovies = organized.curatedSections.firstOrNull { it.id == "curated_latest_movies" }
        assertTrue(topTrending != null && latestMovies != null)

        val trendingKeys = topTrending!!.items.map { HomeCatalogOrganizer.keyOf(it) }.toSet()
        val latestKeys = latestMovies!!.items.map { HomeCatalogOrganizer.keyOf(it) }.toSet()
        assertTrue(trendingKeys.intersect(latestKeys).isEmpty())

        // "عرض الكل" keeps all 24 movies uncapped
        assertEquals(24, organized.fullSectionsById["curated_latest_movies"]?.items?.size)
        // Redundant plugin section duplicating exact same movies is suppressed on Home
        assertTrue(organized.pluginSections.isEmpty())
    }
}
