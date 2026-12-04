package com.ciflix.app.cloudstream

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.plugins.BasePlugin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CloudStreamReleaseCompatTest {

    private class SampleCs3Plugin : BasePlugin() {
        override fun load() {
            registerMainAPI(SampleCs3Provider())
        }
    }

    private class SampleCs3Provider : MainAPI() {
        override var name = "SampleAflaamCompat"
        override var mainUrl = "https://example.invalid"
        override var lang = "ar"
        override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)

        override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? = null
        override suspend fun search(query: String): List<SearchResponse> = emptyList()
    }

    @After
    fun cleanup() {
        APIHolder.clearPluginProviders("test_cs3_plugin")
    }

    @Test
    fun dynamicPluginLoadUsesKotlinSetsAndMapsAndRegistersProvider() {
        val plugin = SampleCs3Plugin().apply {
            filename = "test_cs3_plugin"
        }
        plugin.load()

        val registered = APIHolder.allProviders.withLock { list ->
            list.filter { it.sourcePlugin == "test_cs3_plugin" }
        }
        assertEquals(1, registered.size)
        val provider = registered.first()
        assertEquals("SampleAflaamCompat", provider.name)
        assertTrue(provider.supportedTypes.contains(TvType.Movie))
        assertTrue(provider.supportedTypes.contains(TvType.TvSeries))

        val setsKtClass = Class.forName("kotlin.collections.SetsKt")
        val mapsKtClass = Class.forName("kotlin.collections.MapsKt")
        val collectionsKtClass = Class.forName("kotlin.collections.CollectionsKt")
        val stringsKtClass = Class.forName("kotlin.text.StringsKt")
        assertEquals("kotlin.collections.SetsKt", setsKtClass.name)
        assertEquals("kotlin.collections.MapsKt", mapsKtClass.name)
        assertEquals("kotlin.collections.CollectionsKt", collectionsKtClass.name)
        assertEquals("kotlin.text.StringsKt", stringsKtClass.name)
    }

    @Test
    fun proguardRulesProtectKotlinStdlibAndPluginRuntimeFromR8Removal() {
        val candidates = listOf(
            File("proguard-rules.pro"),
            File("android/app/proguard-rules.pro"),
            File("app/proguard-rules.pro")
        )
        val proguardFile = candidates.firstOrNull { it.exists() }
            ?: error("proguard-rules.pro not found in test working directory")

        val content = proguardFile.readText()
        val requiredRules = listOf(
            "-keep class com.lagradost.**",
            "-keep class kotlin.collections.**",
            "-keep class kotlin.text.**",
            "-keep class kotlin.ranges.**",
            "-keep class kotlin.sequences.**",
            "-keep class kotlin.enums.**",
            "-keep class kotlin.coroutines.**",
            "-keep class kotlin.jvm.**",
            "-keep class kotlinx.coroutines.**",
            "-keep class okhttp3.**",
            "-keep class okio.**",
            "-keep class org.jsoup.**",
            "-keep class com.fasterxml.jackson.**"
        )
        requiredRules.forEach { rule ->
            assertTrue("Missing ProGuard rule: $rule", content.contains(rule))
        }
    }
}
