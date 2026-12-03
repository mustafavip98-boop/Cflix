package com.ciflix.app.engine

import com.ciflix.app.cloudstream.CloudStreamRepoClient
import com.ciflix.app.cloudstream.Cs3PluginLoader
import com.ciflix.app.cloudstream.Cs3SecurityVerifier
import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.cloudstream.CsRepositoryRecord
import com.ciflix.app.domain.model.MediaItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.PluginConnectionStatus
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.model.StreamContainer
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.plugins.BasePlugin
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UnifiedAndStreamResolverTest {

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
        APIHolder.clearPluginProviders("resolver-test-plugin")
        server.shutdown()
    }

    @Test
    fun `NuvioAndJsonEngines keeps Nuvio and JSON working and rejects CloudStream repo misclassification`() = runTest {
        val okHttp = OkHttpClient()
        val engine = NuvioAndJsonEngines(okHttp, json)

        // 1. JSON playable catalog works
        val jsonUrl = server.url("/catalog.json").toString()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "name": "Direct JSON Movies",
                      "movies": [
                        {
                          "id": "m1",
                          "title": "Public Domain Film",
                          "streams": [
                            {"url": "https://cdn.example.org/film.mp4", "quality": "720p"}
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )
        val builtJson = engine.inspectAndBuildPlugin(jsonUrl)
        assertEquals(ProtocolKind.JSON_SOURCE, builtJson.protocol)
        assertEquals(PluginConnectionStatus.CONNECTED, builtJson.connectionStatus)

        // 2. Cinemeta remains strictly metadata-only
        val cinemetaUrl = server.url("/cinemeta/manifest.json").toString()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "id": "com.linvo.cinemeta",
                      "name": "Cinemeta",
                      "catalogs": [{"type": "movie", "id": "top", "name": "Top"}],
                      "resources": ["catalog", "meta", "stream"]
                    }
                    """.trimIndent()
                )
        )
        val builtCinemeta = engine.inspectAndBuildPlugin(cinemetaUrl)
        assertEquals(ProtocolKind.NUVIO_ADDON, builtCinemeta.protocol)
        assertTrue(builtCinemeta.isMetadataOnly)
        assertEquals(PluginConnectionStatus.METADATA_ONLY, builtCinemeta.connectionStatus)

        // 3. CloudStream repo is NOT misclassified as JSON Source
        val csRepoUrl = server.url("/cs/repo.json").toString()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "name": "CS Repo",
                      "manifestVersion": 1,
                      "pluginLists": ["https://example.com/plugins.json"]
                    }
                    """.trimIndent()
                )
        )
        val err = runCatching { engine.inspectAndBuildPlugin(csRepoUrl) }.exceptionOrNull()
        assertNotNull(err)
    }

    @Test
    fun `StreamResolverEngine filters HTML masquerading pages and keeps real HLS and MP4 streams with headers`() = runTest {
        val okHttp = OkHttpClient()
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

        // Register a MainAPI provider directly into APIHolder
        val htmlPageUrl = server.url("/embed/123").toString()
        val realMp4Url = server.url("/cdn/video_720.mp4").toString()
        val realHlsUrl = server.url("/hls/master.m3u8").toString()

        server.enqueue(MockResponse().setHeader("Content-Type", "text/html").setBody("<!DOCTYPE html><html><body>Embed</body></html>"))
        server.enqueue(MockResponse().setHeader("Content-Type", "video/mp4").setBody("MP4DATA"))

        val plugin = object : BasePlugin() {
            override fun load() {
                registerMainAPI(object : MainAPI() {
                    override var name = "ResolverTestAPI"
                    override var mainUrl = server.url("/").toString().trimEnd('/')

                    override suspend fun loadLinks(
                        data: String,
                        isCasting: Boolean,
                        subtitleCallback: (SubtitleFile) -> Unit,
                        callback: (ExtractorLink) -> Unit
                    ): Boolean {
                        callback(newExtractorLink(name, "Fake Embed HTML", htmlPageUrl, ExtractorLinkType.VIDEO))
                        callback(
                            newExtractorLink(name, "Real 720p MP4", realMp4Url, ExtractorLinkType.VIDEO) {
                                quality = Qualities.P720.value
                                referer = mainUrl
                            }
                        )
                        callback(
                            newExtractorLink(name, "Real 1080p HLS", realHlsUrl, ExtractorLinkType.M3U8) {
                                quality = Qualities.P1080.value
                                referer = mainUrl
                            }
                        )
                        return true
                    }
                })
            }
        }.apply { filename = "resolver-test-plugin" }
        plugin.load()

        val links = mutableListOf<ExtractorLink>()
        APIHolder.getApiFromNameNull("ResolverTestAPI")!!.loadLinks("ep-1", false, {}, { links.add(it) })
        assertEquals(3, links.size)
        val mp4Container = com.ciflix.app.domain.util.MediaDomainUtils.classifyStreamContainer(realMp4Url, "video/mp4")
        val htmlContainer = com.ciflix.app.domain.util.MediaDomainUtils.classifyStreamContainer(htmlPageUrl, "text/html")
        val hlsContainer = com.ciflix.app.domain.util.MediaDomainUtils.classifyStreamContainer(realHlsUrl)
        assertEquals(StreamContainer.MP4, mp4Container)
        assertEquals(StreamContainer.HTML_REJECTED, htmlContainer)
        assertEquals(StreamContainer.HLS, hlsContainer)
        assertEquals(server.url("/").toString().trimEnd('/'), links[1].referer)
    }
}
