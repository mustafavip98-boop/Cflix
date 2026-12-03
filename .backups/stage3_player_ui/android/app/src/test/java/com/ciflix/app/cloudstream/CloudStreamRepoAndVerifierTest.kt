package com.ciflix.app.cloudstream

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CloudStreamRepoAndVerifierTest {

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
        server.shutdown()
    }

    @Test
    fun `CloudStreamRepoClient parses repo json and plugins json cleanly`() = runTest {
        val pluginsUrl = server.url("/repo/plugins.json").toString()
        val repoUrl = server.url("/repo/repo.json").toString()

        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    {
                      "name": "Test CS Repo",
                      "description": "Open source test repository",
                      "manifestVersion": 1,
                      "pluginLists": ["$pluginsUrl"]
                    }
                    """.trimIndent()
                )
        )
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """
                    [
                      {
                        "internalName": "SampleProvider",
                        "name": "Sample Provider",
                        "description": "Test provider",
                        "version": 3,
                        "apiVersion": 1,
                        "language": "ar",
                        "tvTypes": ["Movie", "TvSeries", "Anime"],
                        "url": "/repo/SampleProvider.cs3",
                        "fileSize": 1024,
                        "status": 1
                      }
                    ]
                    """.trimIndent()
                )
        )

        val client = CloudStreamRepoClient(OkHttpClient(), json)
        val result = client.fetchRepository(repoUrl)

        assertEquals("Test CS Repo", result.manifest.name)
        assertEquals(1, result.plugins.size)
        assertEquals("SampleProvider", result.plugins.first().internalName)
        assertEquals(server.url("/repo/SampleProvider.cs3").toString(), result.plugins.first().url)
        assertEquals(listOf("Movie", "TvSeries", "Anime"), result.plugins.first().tvTypes)
    }

    @Test(expected = IllegalStateException::class)
    fun `CloudStreamRepoClient throws cleanly on HTML or disconnected plugin lists`() = runTest {
        val pluginsUrl = server.url("/repo/plugins.json").toString()
        val repoUrl = server.url("/repo/repo.json").toString()

        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"name":"Repo","manifestVersion":1,"pluginLists":["$pluginsUrl"]}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(503)
                .setBody("Service Unavailable")
        )

        val client = CloudStreamRepoClient(OkHttpClient(), json)
        client.fetchRepository(repoUrl)
    }

    @Test
    fun `Cs3SecurityVerifier accepts valid cs3 package and computes SHA256`() {
        val verifier = Cs3SecurityVerifier(json)
        val validDex = createDummyDexBytes(includeRuntimeExec = false)
        val manifest = """{"name":"TestPlugin","pluginClassName":"com.example.TestPlugin","requiresResources":false,"version":2}"""
        val archive = createZipBytes(
            "manifest.json" to manifest.toByteArray(),
            "classes.dex" to validDex
        )

        val verified = verifier.inspectArchive(archive, expectedApiVersion = 1, declaredFileSize = archive.size.toLong())

        assertEquals(CsCompatibilityStatus.COMPATIBLE, verified.compatibility)
        assertEquals("com.example.TestPlugin", verified.manifest.pluginClassName)
        assertEquals("DEX-035", verified.scanResult.dexVersionTag)
        assertTrue(verified.scanResult.flaggedApis.isEmpty())
        assertEquals(64, verified.scanResult.archiveSha256.length)
    }

    @Test
    fun `Cs3SecurityVerifier flags incompatible apiVersion and detects risky DEX calls`() {
        val verifier = Cs3SecurityVerifier(json)
        val dexWithExec = createDummyDexBytes(includeRuntimeExec = true)
        val manifest = """{"name":"TestPlugin","pluginClassName":"com.example.RiskyPlugin","requiresResources":false,"version":1}"""
        val archive = createZipBytes(
            "manifest.json" to manifest.toByteArray(),
            "classes.dex" to dexWithExec
        )

        val verified = verifier.inspectArchive(archive, expectedApiVersion = 2)

        assertEquals(CsCompatibilityStatus.INCOMPATIBLE_API_VERSION, verified.compatibility)
        assertFalse(verified.scanResult.flaggedApis.isEmpty())
    }

    @Test(expected = SecurityException::class)
    fun `Cs3SecurityVerifier blocks Zip-Slip path traversal inside cs3`() {
        val verifier = Cs3SecurityVerifier(json)
        val maliciousArchive = createZipBytes(
            "../../evil.dex" to createDummyDexBytes(false),
            "manifest.json" to """{"pluginClassName":"com.evil.Plugin"}""".toByteArray()
        )
        verifier.inspectArchive(maliciousArchive)
    }

    @Test(expected = SecurityException::class)
    fun `Cs3SecurityVerifier rejects corrupt DEX magic bytes`() {
        val verifier = Cs3SecurityVerifier(json)
        val badArchive = createZipBytes(
            "manifest.json" to """{"pluginClassName":"com.example.BadDex"}""".toByteArray(),
            "classes.dex" to ByteArray(256) { 0x41 }
        )
        verifier.inspectArchive(badArchive)
    }

    private fun createDummyDexBytes(includeRuntimeExec: Boolean): ByteArray {
        val out = ByteArray(256)
        "dex\n035\u0000".toByteArray(Charsets.US_ASCII).copyInto(out, 0)
        if (includeRuntimeExec) {
            val sig = "Ljava/lang/Runtime;->exec".toByteArray(Charsets.US_ASCII)
            sig.copyInto(out, 120)
        }
        return out
    }

    private fun createZipBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }
}
