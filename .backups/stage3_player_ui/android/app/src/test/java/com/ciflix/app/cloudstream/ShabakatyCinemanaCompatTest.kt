package com.ciflix.app.cloudstream

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.Actor
import com.lagradost.cloudstream3.ActorData
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.Score
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newEpisode
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.newSearchResponseList
import com.lagradost.cloudstream3.newTvSeriesLoadResponse
import com.lagradost.cloudstream3.newTvSeriesSearchResponse
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ShabakatyCinemanaCompatTest {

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
        app.baseClient = OkHttpClient()
    }

    @After
    fun teardown() {
        APIHolder.clearPluginProviders("cinemana-compat-test")
        server.shutdown()
    }

    @Test
    fun `Cs3SecurityVerifier validates ShabakatyCinemana v5 manifest and DEX035 layout`() {
        val manifestJson = """
            {"requiresResources":false,"version":5,"pluginClassName":"com.cinemana.CinemanaPlugin","name":"ShabakatyCinemana"}
        """.trimIndent()
        val dexBytes = ByteArray(128).apply {
            "dex\n035\u0000".encodeToByteArray().copyInto(this, 0)
        }
        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifestJson.encodeToByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("classes.dex"))
                zos.write(dexBytes)
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val verified = Cs3SecurityVerifier(json).inspectArchive(
            archiveBytes = zipBytes,
            expectedApiVersion = 1,
            declaredFileSize = zipBytes.size.toLong()
        )
        assertEquals(CsCompatibilityStatus.COMPATIBLE, verified.compatibility)
        assertEquals("com.cinemana.CinemanaPlugin", verified.manifest.pluginClassName)
        assertEquals(5, verified.manifest.version)
        assertEquals("DEX-035", verified.scanResult.dexVersionTag)
    }

    @Test
    fun `CloudStream ABI signatures match ShabakatyCinemana DEX descriptors including nullable hasNext and opaque Episode data`() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')

        val homeJson = """
            [{"nb":"101","ar_title":"فيلم تجريبي","en_title":"Sample Movie","kind":"1","stars":"8.4","imgObjUrl":"$baseUrl/p/101.jpg"}]
        """.trimIndent()
        val searchJson = """
            [{"nb":"202","ar_title":"مسلسل تجريبي","en_title":"Sample Series","kind":"2","stars":"9.1","imgObjUrl":"$baseUrl/p/202.jpg"}]
        """.trimIndent()
        val seriesInfoJson = """
            {"nb":"202","en_title":"Sample Series","ar_content":"وصف المسلسل","year":"2024","stars":"9.1"}
        """.trimIndent()
        val seasonsJson = """
            [{"nb":"20201","season":"1","episodeNummer":"1","en_title":"الحلقة 1","imgObjUrl":"$baseUrl/ep/1.jpg"}]
        """.trimIndent()
        val linksJson = """
            {"videos":[{"resolution":"1080p","videoUrl":"$baseUrl/cdn/ep1_1080.mp4"}],"subs":[{"name":"Arabic","file":"$baseUrl/subs/ar.srt"}]}
        """.trimIndent()

        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(homeJson))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(searchJson))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(seriesInfoJson))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(seasonsJson))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(linksJson))

        class CinemanaLikePlugin(private val apiBase: String) : Plugin() {
            override fun load() {
                registerMainAPI(object : MainAPI() {
                    override var name = "Cinemana"
                    override var mainUrl = apiBase
                    override var lang = "ar"
                    override val hasMainPage = true
                    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)
                    override val mainPage = mainPageOf("$apiBase/api/android/video/V/2?videoKind=1" to "أحدث الأفلام")

                    override suspend fun getMainPage(page: Int, request: MainPageRequest) = run {
                        val items = app.get(request.data).parsedSafe<List<Map<String, String>>>().orEmpty()
                        val list = items.map { row ->
                            newMovieSearchResponse(
                                row["ar_title"] ?: row["en_title"] ?: "",
                                row["nb"].orEmpty(),
                                TvType.Movie
                            ) {
                                posterUrl = row["imgObjUrl"]
                                score = Score.from10(row["stars"]?.toFloatOrNull())
                            }
                        }
                        // Exact descriptor: newHomePageResponse(List<HomePageList>, Boolean?)
                        newHomePageResponse(listOf(HomePageList(request.name, list, false)), false)
                    }

                    override suspend fun search(query: String, page: Int) = run {
                        val items = app.get("$mainUrl/api/android/AdvancedSearch?videoTitle=$query").parsedSafe<List<Map<String, String>>>().orEmpty()
                        val hits = items.map { row ->
                            newTvSeriesSearchResponse(
                                row["ar_title"] ?: "",
                                row["nb"].orEmpty(),
                                TvType.TvSeries
                            ) {
                                posterUrl = row["imgObjUrl"]
                                score = Score.from10(row["stars"]?.toFloatOrNull())
                            }
                        }
                        newSearchResponseList(hits, false)
                    }

                    override suspend fun load(url: String) = run {
                        val id = url.substringAfterLast('/')
                        val info = app.get("$mainUrl/api/android/allVideoInfo/id/$id").parsedSafe<Map<String, String>>().orEmpty()
                        val epsRaw = app.get("$mainUrl/api/android/videoSeason/id/$id").parsedSafe<List<Map<String, String>>>().orEmpty()
                        val episodes = epsRaw.map { ep ->
                            // Must NOT corrupt numeric ID with fixUrl()
                            newEpisode<String>(ep["nb"].orEmpty()) {
                                this.name = ep["en_title"]
                                this.season = ep["season"]?.toIntOrNull()
                                this.episode = ep["episodeNummer"]?.toIntOrNull()
                                this.posterUrl = ep["imgObjUrl"]
                            }
                        }
                        newTvSeriesLoadResponse(info["en_title"] ?: "Series", url, TvType.TvSeries, episodes) {
                            plot = info["ar_content"]
                            year = info["year"]?.toIntOrNull()
                            score = Score.from10(info["stars"]?.toFloatOrNull())
                            actors = listOf(ActorData(Actor("Test Actor", null)))
                        }
                    }

                    override suspend fun loadLinks(
                        data: String,
                        isCasting: Boolean,
                        subtitleCallback: (SubtitleFile) -> Unit,
                        callback: (ExtractorLink) -> Unit
                    ): Boolean {
                        val raw = app.get("$mainUrl/api/android/transcoddedFiles/id/$data").text
                        assertTrue("Episode data must remain raw ID without fixUrl prefix", data == "20201")
                        val streamUrl = raw.substringAfter("\"videoUrl\":\"").substringBefore("\"")
                        val subUrl = raw.substringAfter("\"file\":\"").substringBefore("\"")
                        subtitleCallback(SubtitleFile("Arabic", subUrl))
                        callback(
                            newExtractorLink(name, "Cinemana 1080p", streamUrl, ExtractorLinkType.VIDEO) {
                                quality = Qualities.P1080.value
                                referer = mainUrl
                            }
                        )
                        return true
                    }
                })
            }
        }

        val plugin = CinemanaLikePlugin(baseUrl).apply { filename = "cinemana-compat-test" }
        plugin.load()

        val api = APIHolder.getApiFromNameNull("Cinemana")
        assertNotNull(api)

        val home = api!!.getMainPage(1, MainPageRequest("أحدث الأفلام", api.mainPage.first().data))
        assertEquals(1, home?.items?.size)
        assertEquals(8.4f, home!!.items.first().list.first().score!!.toFloat(), 0.05f)

        val searchResp = api.search("تجريبي", 1)
        assertEquals(1, searchResp?.items?.size)

        val detail = api.load(searchResp!!.items.first().url) as TvSeriesLoadResponse
        assertEquals("Sample Series", detail.name)
        assertEquals(1, detail.episodes.size)
        assertEquals("20201", detail.episodes.first().data)

        val links = mutableListOf<ExtractorLink>()
        val subs = mutableListOf<SubtitleFile>()
        val ok = api.loadLinks(detail.episodes.first().data, false, { subs.add(it) }, { links.add(it) })
        assertTrue(ok)
        assertEquals(1, links.size)
        assertEquals("$baseUrl/cdn/ep1_1080.mp4", links.first().url)
        assertEquals(1080, links.first().quality)
        assertEquals(1, subs.size)
        assertEquals("Arabic", subs.first().lang)
    }
}
