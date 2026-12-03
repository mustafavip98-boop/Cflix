package com.ciflix.app.engine

import android.content.ContextWrapper
import com.ciflix.app.cloudstream.Cs3PluginLoader
import com.ciflix.app.cloudstream.Cs3SecurityVerifier
import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.cloudstream.CsRepositoryRecord
import com.ciflix.app.domain.model.PluginConnectionStatus
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.ProtocolKind
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.ciflix.app.domain.repository.PluginRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class UnifiedHomeCacheTest {

    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `loadHome uses cached result on repeat visits unless forceRefresh is true`() = runTest {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
            coerceInputValues = true
        }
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
        val verifier = Cs3SecurityVerifier(json)
        val pluginLoader = Cs3PluginLoader(ContextWrapper(null), okHttp, verifier)
        val csEngine = CloudStreamProtocolEngine(fakeCsRepo, pluginLoader)

        val catalogUrl = server.url("/movies.json").toString()
        val jsonBody = """
            {
              "name": "Test JSON",
              "movies": [
                { "id": "m1", "title": "Cached Movie", "year": 2024 }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(jsonBody))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(jsonBody))

        val plugin = PluginSource(
            id = "p_json_1",
            manifestId = "p_json_1",
            name = "Test JSON",
            description = "Test",
            version = "1.0",
            sourceUrl = catalogUrl,
            baseUrl = server.url("/").toString(),
            protocol = ProtocolKind.JSON_SOURCE,
            enabled = true,
            supportsCatalog = true,
            supportsSearch = true,
            supportsMeta = true,
            supportsStream = false,
            isMetadataOnly = false,
            connectionStatus = PluginConnectionStatus.CONNECTED
        )
        val pluginRepo = object : PluginRepository {
            private val flow = MutableStateFlow(listOf(plugin))
            override fun observePlugins(): Flow<List<PluginSource>> = flow
            override suspend fun savePlugin(plugin: PluginSource) {}
            override suspend fun setPluginEnabled(pluginId: String, enabled: Boolean) {}
            override suspend fun deletePlugin(pluginId: String) {}
        }

        val streamResolver = StreamResolverEngine(csEngine, nuvioAndJson, okHttp)
        val engine = UnifiedMediaEngine(pluginRepo, nuvioAndJson, csEngine, streamResolver)

        val first = engine.loadHome(forceRefresh = false)
        assertEquals(1, first.sections.size)
        assertEquals(1, server.requestCount)

        // Second call without forceRefresh should hit cache -> requestCount stays 1
        val second = engine.loadHome(forceRefresh = false)
        assertEquals(1, second.sections.size)
        assertEquals(1, server.requestCount)

        // Third call with forceRefresh = true hits network -> requestCount becomes 2
        val third = engine.loadHome(forceRefresh = true)
        assertEquals(1, third.sections.size)
        assertEquals(2, server.requestCount)
    }
}
