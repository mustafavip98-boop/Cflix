package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.AppUtils.toJson
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.ResponseParser
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass

private val jsonResponseParser = object : ResponseParser {
    override fun <T : Any> parse(text: String, kClass: KClass<T>): T {
        return parseJson(text, kClass)
    }

    override fun <T : Any> parseSafe(text: String, kClass: KClass<T>): T? {
        return try {
            parse(text, kClass)
        } catch (_: Throwable) {
            null
        }
    }

    override fun writeValueAsString(obj: Any): String {
        return obj.toJson()
    }
}

private fun buildDefaultClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

var app: Requests = Requests(
    baseClient = buildDefaultClient(),
    defaultHeaders = mapOf("user-agent" to USER_AGENT),
    responseParser = jsonResponseParser
)

/**
 * Compatibility reference for plugins expecting insecureApp.
 * Security policy: TLS verification remains enabled to protect user traffic.
 */
var insecureApp: Requests = Requests(
    baseClient = buildDefaultClient(),
    defaultHeaders = mapOf("user-agent" to USER_AGENT),
    responseParser = jsonResponseParser
)

object CloudStreamHttpBridge {
    fun bindClient(client: OkHttpClient) {
        app.baseClient = client
        insecureApp.baseClient = client
    }
}
