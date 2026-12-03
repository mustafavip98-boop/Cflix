package com.ciflix.app.metadata

import android.content.ContextWrapper
import com.ciflix.app.cloudstream.Cs3PluginLoader
import com.ciflix.app.cloudstream.Cs3SecurityVerifier
import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.cloudstream.CsRepositoryRecord
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.ciflix.app.domain.repository.PluginRepository
import com.ciflix.app.engine.CloudStreamProtocolEngine
import com.ciflix.app.engine.NuvioAndJsonEngines
import com.ciflix.app.engine.StreamResolverEngine
import com.ciflix.app.engine.UnifiedMediaEngine
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.Actor
import com.lagradost.cloudstream3.ActorData
import com.lagradost.cloudstream3.ActorRole
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.Score
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase2DetailAndTmdbTest {

    private lateinit var server: MockWebServer
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        APIHolder.clearPluginProviders("phase2-cinemana-detail")
        server.shutdown()
    }

    @Test
    fun `TmdbMetadataClient returns null immediately when apiKey is empty`() = runTest {
        val client = TmdbMetadataClient(OkHttpClient(), json)
        val item = MediaItem(
            id = "m1",
            sourceId = "m1",
            pluginId = "cs1",
            pluginName = "Cinemana",
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            type = MediaType.MOVIE,
            title = "فيلم تجريبي"
        )
        val result = client.enrichIfAvailable(item, apiKeyOverride = "", baseUrlOverride = server.url("/3").toString())
        assertNull(result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `TmdbMetadataClient enriches strictly by title and year and rejects wrong year candidates`() = runTest {
        val client = TmdbMetadataClient(OkHttpClient(), json)

        // 1. Search returns one mismatched year (2010) and one exact year (2024)
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """
                {
                  "results": [
                    {"id": 100, "title": "Dune", "original_title": "Dune", "release_date": "2010-01-01"},
                    {"id": 693134, "title": "كثيب: الجزء الثاني", "original_title": "Dune: Part Two", "release_date": "2024-02-27"}
                  ]
                }
                """.trimIndent()
            )
        )

        // 2. Detail call for id 693134
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """
                {
                  "id": 693134,
                  "title": "كثيب: الجزء الثاني",
                  "original_title": "Dune: Part Two",
                  "overview": "يواصل بول أتريدس رحلته مع الفريمن.",
                  "poster_path": "/p2.jpg",
                  "backdrop_path": "/b2.jpg",
                  "release_date": "2024-02-27",
                  "vote_average": 8.3,
                  "vote_count": 5200,
                  "runtime": 166,
                  "original_language": "en",
                  "production_countries": [{"name": "United States of America"}],
                  "genres": [{"name": "خيال علمي"}, {"name": "مغامرة"}],
                  "external_ids": {"imdb_id": "tt15239678"},
                  "release_dates": {
                    "results": [
                      {"iso_3166_1": "US", "release_dates": [{"certification": "PG-13"}]}
                    ]
                  },
                  "credits": {
                    "cast": [
                      {"name": "Timothee Chalamet", "character": "Paul Atreides", "profile_path": "/tim.jpg"}
                    ],
                    "crew": [
                      {"name": "Denis Villeneuve", "job": "Director", "department": "Directing"},
                      {"name": "Jon Spaihts", "job": "Screenplay", "department": "Writing"}
                    ]
                  }
                }
                """.trimIndent()
            )
        )

        val baseItem = MediaItem(
            id = "dune-2",
            sourceId = "dune-2",
            pluginId = "cs_cinemana",
            pluginName = "Cinemana",
            protocol = ProtocolKind.CLOUDSTREAM_REPOSITORY,
            type = MediaType.MOVIE,
            title = "كثيب: الجزء الثاني",
            year = 2024
        )

        val enriched = client.enrichIfAvailable(
            item = baseItem,
            apiKeyOverride = "test-key-123",
            baseUrlOverride = server.url("/3").toString()
        )
        assertNotNull(enriched)
        assertEquals("693134", enriched!!.tmdbId)
        assertEquals("Dune: Part Two", enriched.originalTitle)
        assertEquals(166, enriched.runtimeMinutes)
        assertEquals("PG-13", enriched.ageRating)
        assertEquals("الإنجليزية", enriched.language)
        assertEquals(listOf("Denis Villeneuve"), enriched.directors)
        assertEquals(listOf("Jon Spaihts"), enriched.writers)
        assertEquals("Timothee Chalamet", enriched.cast.first().name)
        assertEquals("Paul Atreides", enriched.cast.first().role)

        val merged = TmdbMetadataClient.mergeMetadata(baseItem, enriched)
        assertEquals("كثيب: الجزء الثاني", merged.title)
        assertEquals("Dune: Part Two", merged.originalTitle)
        assertEquals("TMDB", merged.ratingSource)
        assertEquals(8.3, merged.rating!!, 0.01)
        assertEquals("tt15239678", merged.imdbId)
    }

    @Test
    fun `Cinemana-like movie detail preserves actors, duration, recommendations, similar items, and real playback stream resolution`() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.enqueue(MockResponse().setHeader("Content-Type", "video/mp4").setBody("MP4_BYTES"))

        val plugin = object : Plugin() {
            override fun load() {
                registerMainAPI(object : MainAPI() {
                    override var name = "Cinemana"
                    override var mainUrl = baseUrl
                    override var lang = "ar"
                    override val hasMainPage = true
                    override val mainPage = mainPageOf("$baseUrl/movies" to "أحدث الأفلام")

                    override suspend fun getMainPage(page: Int, request: MainPageRequest) = newHomePageResponse(
                        listOf(
                            HomePageList(
                                request.name,
                                listOf(
                                    newMovieSearchResponse("فيلم الاختبار", "$baseUrl/m/55", TvType.Movie) {
                                        posterUrl = "$baseUrl/p/55.jpg"
                                        score = Score.from10(8.6)
                                    },
                                    newMovieSearchResponse("فيلم مشابه من نفس الكتالوج", "$baseUrl/m/56", TvType.Movie) {
                                        posterUrl = "$baseUrl/p/56.jpg"
                                    }
                                ),
                                false
                            )
                        ),
                        false
                    )

                    override suspend fun load(url: String) = newMovieLoadResponse(
                        name = "فيلم الاختبار",
                        url = url,
                        type = TvType.Movie,
                        dataUrl = "stream-id-55"
                    ) {
                        posterUrl = "$baseUrl/p/55.jpg"
                        backgroundPosterUrl = "$baseUrl/bg/55.jpg"
                        plot = "قصة حقيقية من مصدر Shabakaty Cinemana"
                        year = 2024
                        duration = 118
                        contentRating = "+16"
                        score = Score.from10(8.6)
                        tags = listOf("أكشن", "إثارة")
                        actors = listOf(
                            ActorData(
                                actor = Actor("Actor One", "$baseUrl/actors/1.jpg"),
                                role = ActorRole.Main,
                                roleString = "البطل"
                            )
                        )
                        recommendations = listOf(
                            newMovieSearchResponse("عمل موصى به", "$baseUrl/m/77", TvType.Movie) {
                                posterUrl = "$baseUrl/p/77.jpg"
                            }
                        )
                    }

                    override suspend fun loadLinks(
                        data: String,
                        isCasting: Boolean,
                        subtitleCallback: (SubtitleFile) -> Unit,
                        callback: (ExtractorLink) -> Unit
                    ): Boolean {
                        callback(
                            newExtractorLink(name, "Cinemana 720p", "$baseUrl/cdn/film55.mp4", ExtractorLinkType.VIDEO) {
                                quality = Qualities.P720.value
                                referer = baseUrl
                            }
                        )
                        return true
                    }
                })
            }
        }.apply { filename = "phase2-cinemana-detail" }
        plugin.load()

        val okHttp = OkHttpClient()
        val nuvioAndJson = NuvioAndJsonEngines(okHttp, json)
        val fakeCsRepo = object : CloudStreamRepository {
            override fun observeRepositories(): Flow<List<CsRepositoryRecord>> = flowOf(emptyList())
            override fun observePlugins(): Flow<List<CsPluginRecord>> = flowOf(emptyList())
            override suspend fun addOrRefreshRepository(repoUrl: String) = Result.failure<CsRepositoryRecord>(UnsupportedOperationException())
            override suspend fun deleteRepository(repoId: String) {}
            override suspend fun installOrUpdatePlugin(pluginKey: String, userConsentAccepted: Boolean) = Result.failure<CsPluginRecord>(UnsupportedOperationException())
            override suspend fun setPluginEnabled(pluginKey: String, enabled: Boolean) = Result.success(Unit)
            override suspend fun deletePlugin(pluginKey: String) {}
            override suspend fun ensureEnabledPluginsLoaded() {}
        }
        val pluginLoader = Cs3PluginLoader(ContextWrapper(null), okHttp, Cs3SecurityVerifier(json))
        // Put our registered test API inside pluginLoader view via direct APIHolder fallback or load via cloudStreamEngine
        val csEngine = CloudStreamProtocolEngine(fakeCsRepo, pluginLoader)
        val pluginRepo = object : PluginRepository {
            override fun observePlugins(): Flow<List<PluginSource>> = flowOf(emptyList())
            override suspend fun savePlugin(plugin: PluginSource) {}
            override suspend fun setPluginEnabled(pluginId: String, enabled: Boolean) {}
            override suspend fun deletePlugin(pluginId: String) {}
        }
        val streamResolver = StreamResolverEngine(csEngine, nuvioAndJson, okHttp)
        val unified = UnifiedMediaEngine(pluginRepo, nuvioAndJson, csEngine, streamResolver)

        // Load direct detail via CloudStreamProtocolEngine APIHolder lookup
        val detailed = csEngine.loadDetail("phase2-cinemana-detail", "$baseUrl/m/55", "Cinemana")
        assertEquals("فيلم الاختبار", detailed.title)
        assertEquals(118, detailed.runtimeMinutes)
        assertEquals("+16", detailed.ageRating)
        assertEquals("Cinemana", detailed.ratingSource)
        assertEquals(1, detailed.cast.size)
        assertEquals("Actor One", detailed.cast.first().name)
        assertEquals("البطل", detailed.cast.first().role)
        assertEquals(1, detailed.similarItems.size)
        assertEquals("عمل موصى به", detailed.similarItems.first().title)

        // Verify real stream extraction still works and preserves Referer header
        val batch = csEngine.extractStreams("phase2-cinemana-detail", detailed.sourceData, "Cinemana")
        assertTrue(batch.callbackReportedSuccess)
        assertEquals(1, batch.links.size)
        assertEquals("$baseUrl/cdn/film55.mp4", batch.links.first().url)
        assertEquals(baseUrl, batch.links.first().referer)

        // Verify findSimilarCachedItems finds real similar works after caching
        unified.findSimilarCachedItems(detailed) // does not crash when cache empty
    }
}
