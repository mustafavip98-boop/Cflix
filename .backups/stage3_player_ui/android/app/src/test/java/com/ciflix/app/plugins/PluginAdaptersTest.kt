package com.ciflix.app.plugins

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginAdaptersTest {

    @Test
    fun `NuvioAddonAdapter isolates Cinemeta as metadata-only without stream playback`() = runTest {
        val adapter = NuvioAddonAdapter()
        val manifest = """
            {
              "id": "com.linvo.cinemeta",
              "name": "Cinemeta",
              "catalog": "/catalog",
              "meta": "/meta",
              "stream": "/stream"
            }
        """.trimIndent()

        val capabilities = adapter.inspectManifest(manifest, "https://v3-cinemeta.strem.io/manifest.json")

        assertTrue(capabilities.runnable)
        assertTrue(capabilities.isMetadataOnly)
        assertTrue(capabilities.supportsCatalog)
        assertTrue(capabilities.supportsMeta)
        assertFalse(capabilities.supportsStream)
        assertNotNull(capabilities.runtimeConstraint)
    }

    @Test
    fun `NuvioAddonAdapter enables stream support for non-metadata addons`() = runTest {
        val adapter = NuvioAddonAdapter()
        val manifest = """
            {
              "id": "org.example.streams",
              "name": "Direct Streams",
              "catalog": "/catalog",
              "search": "/search",
              "meta": "/meta",
              "stream": "/stream"
            }
        """.trimIndent()

        val capabilities = adapter.inspectManifest(manifest, "https://addon.example.org/manifest.json")

        assertTrue(capabilities.runnable)
        assertFalse(capabilities.isMetadataOnly)
        assertTrue(capabilities.supportsCatalog)
        assertTrue(capabilities.supportsSearch)
        assertTrue(capabilities.supportsMeta)
        assertTrue(capabilities.supportsStream)
    }

    @Test
    fun `JsonSourceAdapter distinguishes catalog-only JSON from playable JSON sources`() = runTest {
        val adapter = JsonSourceAdapter()

        val catalogOnly = """{"name": "Curated List", "movies": [{"id": "1", "title": "Film"}]}"""
        val catalogCaps = adapter.inspectManifest(catalogOnly, "https://example.com/catalog.json")
        assertTrue(catalogCaps.runnable)
        assertTrue(catalogCaps.isMetadataOnly)
        assertTrue(catalogCaps.supportsCatalog)
        assertFalse(catalogCaps.supportsStream)

        val playableJson = """{"name": "Direct JSON", "items": [{"id": "1", "streams": [{"url": "https://cdn.example.com/a.m3u8"}]}]}"""
        val playableCaps = adapter.inspectManifest(playableJson, "https://example.com/direct.json")
        assertTrue(playableCaps.runnable)
        assertFalse(playableCaps.isMetadataOnly)
        assertTrue(playableCaps.supportsStream)
    }

    @Test
    fun `CloudStreamRepositoryAdapter defers cs3 execution until sandbox phase`() = runTest {
        val adapter = CloudStreamRepositoryAdapter()
        val repoJson = """
            {
              "name": "Cinemana Repo",
              "description": "CloudStream repo",
              "manifestVersion": 1,
              "pluginLists": ["https://raw.githubusercontent.com/example/repo/main/plugins.json"]
            }
        """.trimIndent()

        val capabilities = adapter.inspectManifest(repoJson, "https://raw.githubusercontent.com/example/repo/main/repo.json")

        assertFalse(capabilities.runnable)
        assertFalse(capabilities.supportsStream)
        assertNotNull(capabilities.runtimeConstraint)
        assertEquals(emptyList<ResolvedStream>(), adapter.resolveStreams("123", "movie"))
    }
}
