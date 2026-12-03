package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.api.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.utils.ExtractorApi
import com.lagradost.cloudstream3.utils.extractorApis
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val PLUGIN_TAG = "PluginInstance"

@Suppress("unused")
@Target(AnnotationTarget.CLASS)
annotation class CloudstreamPlugin

abstract class BasePlugin {
    var filename: String? = null

    @Deprecated(
        "Renamed to `filename`",
        replaceWith = ReplaceWith("filename"),
        level = DeprecationLevel.ERROR
    )
    var __filename: String?
        get() = filename
        set(value) {
            filename = value
        }

    fun registerMainAPI(element: MainAPI) {
        Log.i(PLUGIN_TAG, "Adding ${element.name} (${element.mainUrl}) MainAPI")
        element.sourcePlugin = this.filename
        APIHolder.allProviders.add(element)
        APIHolder.addPluginMapping(element)
    }

    fun registerExtractorAPI(element: ExtractorApi) {
        Log.i(PLUGIN_TAG, "Adding ${element.name} (${element.mainUrl}) ExtractorApi")
        element.sourcePlugin = this.filename
        extractorApis.add(element)
    }

    @Throws(Throwable::class)
    open fun beforeUnload() {
    }

    @Throws(Throwable::class)
    open fun load() {
    }

    @Serializable
    class Manifest {
        @JsonProperty("name")
        @SerialName("name")
        var name: String? = null

        @JsonProperty("pluginClassName")
        @SerialName("pluginClassName")
        var pluginClassName: String? = null

        @JsonProperty("requiresResources")
        @SerialName("requiresResources")
        var requiresResources: Boolean = false

        @JsonProperty("version")
        @SerialName("version")
        var version: Int? = null
    }
}

abstract class Plugin : BasePlugin() {
    var resources: Resources? = null
    var openSettings: ((context: Context) -> Unit)? = null

    @Throws(Throwable::class)
    open fun load(context: Context) {
        load()
    }
}
