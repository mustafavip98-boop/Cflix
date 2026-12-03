package com.ciflix.app.cloudstream

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newEpisode
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newSubtitleFile
import com.lagradost.cloudstream3.newTvSeriesLoadResponse
import com.lagradost.cloudstream3.newTvSeriesSearchResponse
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CloudStreamCompatRuntimeTest {

    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        app.baseClient = OkHttpClient()
    }

    @After
    fun teardown() {
        APIHolder.clearPluginProviders("test-open-plugin")
        server.shutdown()
    }

    @Test
    fun `MainAPI compatibility contract supports plugin registration, search, load, episodes, and loadLinks with Referer`() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')

        val searchHtml = """
            <html><body>
              <div class="card">
                <a href="/series/show-42" title="Test Anime">Test Anime</a>
                <img src="/posters/42.jpg" />
              </div>
            </body></html>
        """.trimIndent()

        val detailHtml = """
            <html><body>
              <h1>Test Anime</h1>
              <p class="plot">Open source integration test show.</p>
              <a class="ep" data-ep="1" href="/watch/42/ep1">Episode 1</a>
            </body></html>
        """.trimIndent()

        val watchJson = """
            {"stream":"$baseUrl/cdn/master.m3u8","sub":"$baseUrl/subs/ar.vtt"}
        """.trimIndent()

        server.enqueue(MockResponse().setHeader("Content-Type", "text/html").setBody(searchHtml))
        server.enqueue(MockResponse().setHeader("Content-Type", "text/html").setBody(detailHtml))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(watchJson))

        class TestOpenPlugin(private val apiBase: String) : BasePlugin() {
            override fun load() {
                registerMainAPI(object : MainAPI() {
                    override var name = "OpenTestProvider"
                    override var mainUrl = apiBase
                    override var lang = "ar"
                    override val hasMainPage = true
                    override val supportedTypes = setOf(TvType.TvSeries, TvType.Anime)
                    override val mainPage = mainPageOf("$apiBase/latest" to "أحدث الحلقات")

                    override suspend fun getMainPage(page: Int, request: MainPageRequest) =
                        newHomePageResponse(request.name, emptyList())

                    override suspend fun search(query: String): List<SearchResponse> {
                        val doc = app.get("$mainUrl/search?q=$query").document
                        return doc.select("div.card").map { el ->
                            val link = el.selectFirst("a")!!
                            newTvSeriesSearchResponse(link.text(), link.attr("href"), TvType.Anime) {
                                posterUrl = el.selectFirst("img")?.attr("src")
                            }
                        }
                    }

                    override suspend fun load(url: String): LoadResponse {
                        val doc = app.get(fixUrl(url)).document
                        val eps = doc.select("a.ep").map { a ->
                            newEpisode(a.attr("href")) {
                                name = a.text()
                                season = 1
                                episode = a.attr("data-ep").toIntOrNull()
                            }
                        }
                        return newTvSeriesLoadResponse(doc.selectFirst("h1")!!.text(), url, TvType.Anime, eps) {
                            plot = doc.selectFirst("p.plot")?.text()
                        }
                    }

                    override suspend fun loadLinks(
                        data: String,
                        isCasting: Boolean,
                        subtitleCallback: (SubtitleFile) -> Unit,
                        callback: (ExtractorLink) -> Unit
                    ): Boolean {
                        val resp = app.get(fixUrl(data), referer = mainUrl)
                        val body = resp.text
                        val streamUrl = body.substringAfter("\"stream\":\"").substringBefore("\"")
                        val subUrl = body.substringAfter("\"sub\":\"").substringBefore("\"")
                        subtitleCallback(newSubtitleFile("ar", subUrl))
                        callback(
                            newExtractorLink(name, "1080p HLS", streamUrl, ExtractorLinkType.M3U8) {
                                this.referer = mainUrl
                                this.quality = Qualities.P1080.value
                                this.headers = mapOf("X-Test-Header" to "ciflix")
                            }
                        )
                        return true
                    }
                })
            }
        }

        val plugin = TestOpenPlugin(baseUrl).apply { filename = "test-open-plugin" }
        plugin.load()

        val provider = APIHolder.getApiFromNameNull("OpenTestProvider")!!
        val searchHits = provider.search("Test")!!
        assertEquals(1, searchHits.size)
        assertEquals("$baseUrl/series/show-42", searchHits.first().url)

        val detail = provider.load(searchHits.first().url) as TvSeriesLoadResponse
        assertEquals("Test Anime", detail.name)
        assertEquals(1, detail.episodes.size)
        val firstEpisode: Episode = detail.episodes.first()

        val collectedLinks = mutableListOf<ExtractorLink>()
        val collectedSubs = mutableListOf<SubtitleFile>()
        val ok = provider.loadLinks(firstEpisode.data, false, { collectedSubs.add(it) }, { collectedLinks.add(it) })

        assertTrue(ok)
        assertEquals(1, collectedLinks.size)
        assertEquals("$baseUrl/cdn/master.m3u8", collectedLinks.first().url)
        assertEquals(baseUrl, collectedLinks.first().referer)
        assertEquals("ciflix", collectedLinks.first().getAllHeaders()["X-Test-Header"])
        assertEquals(1, collectedSubs.size)
        assertEquals("ar", collectedSubs.first().lang)

        // Verify HTTP Referer header was actually sent on loadLinks
        server.takeRequest() // search
        server.takeRequest() // detail
        val loadLinksReq = server.takeRequest()
        assertEquals(baseUrl, loadLinksReq.getHeader("Referer"))
    }
}
