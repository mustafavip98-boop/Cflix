package com.lagradost.nicehttp

import com.ciflix.app.domain.util.MediaDomainUtils
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.reflect.KClass

object RequestBodyTypes {
    const val JSON = "application/json; charset=utf-8"
    const val TEXT = "text/plain; charset=utf-8"
}

data class NiceFile(
    val name: String,
    val fileName: String,
    val bytes: ByteArray,
    val contentType: String? = "application/octet-stream"
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NiceFile) return false
        return name == other.name && fileName == other.fileName && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

interface ResponseParser {
    fun <T : Any> parse(text: String, kClass: KClass<T>): T
    fun <T : Any> parseSafe(text: String, kClass: KClass<T>): T?
    fun writeValueAsString(obj: Any): String
}

fun Headers.getCookies(cookieKey: String = "set-cookie"): Map<String, String> {
    val result = linkedMapOf<String, String>()
    for (raw in values(cookieKey)) {
        if (cookieKey.equals("set-cookie", ignoreCase = true)) {
            val pair = raw.substringBefore(';').trim()
            val idx = pair.indexOf('=')
            if (idx > 0) {
                result[pair.substring(0, idx).trim()] = pair.substring(idx + 1).trim()
            }
        } else {
            for (part in raw.split(';')) {
                val trimmed = part.trim()
                val idx = trimmed.indexOf('=')
                if (idx > 0) {
                    result[trimmed.substring(0, idx).trim()] = trimmed.substring(idx + 1).trim()
                }
            }
        }
    }
    return result
}

val Response.cookies: Map<String, String>
    get() = headers.getCookies("set-cookie")

val Request.cookies: Map<String, String>
    get() = headers.getCookies("Cookie")

class NiceResponse(
    val okhttpResponse: Response,
    val parser: ResponseParser?
) {
    companion object {
        const val MAX_TEXT_SIZE: Long = 5_000_000L
    }

    private var consumedBody = false
    private var cachedText: String? = null

    val url: String by lazy { okhttpResponse.request.url.toString() }
    val cookies: Map<String, String> by lazy { okhttpResponse.cookies }
    val body: ResponseBody? by lazy { okhttpResponse.body }
    val code: Int = okhttpResponse.code
    val headers: Headers = okhttpResponse.headers
    val size: Long? by lazy { okhttpResponse.headers["content-length"]?.toLongOrNull() }
    val isSuccessful: Boolean = okhttpResponse.isSuccessful

    val text: String by lazy {
        synchronized(this) {
            cachedText?.let { return@lazy it }
            if (consumedBody) return@lazy ""
            consumedBody = true
            val contentLen = size
            if (contentLen != null && contentLen > MAX_TEXT_SIZE) {
                body?.close()
                throw IllegalStateException("Response exceeds safe text buffer ($MAX_TEXT_SIZE bytes)")
            }
            val raw = body?.use { responseBody ->
                val bytes = responseBody.source().let { src ->
                    src.request(MAX_TEXT_SIZE + 1)
                    val buf = src.buffer
                    if (buf.size > MAX_TEXT_SIZE) {
                        throw IllegalStateException("Response stream exceeds $MAX_TEXT_SIZE bytes")
                    }
                    buf.readByteArray()
                }
                bytes.toString(Charsets.UTF_8)
            }.orEmpty()
            cachedText = raw
            raw
        }
    }

    val textLarge: String by lazy {
        synchronized(this) {
            cachedText?.let { return@lazy it }
            if (consumedBody) return@lazy ""
            consumedBody = true
            val raw = body?.use { it.string() }.orEmpty()
            cachedText = raw
            raw
        }
    }

    val document: Document by lazy { Jsoup.parse(text, url) }
    val documentLarge: Document by lazy { Jsoup.parse(textLarge, url) }

    inline fun <reified T : Any> parsed(): T {
        val activeParser = parser ?: throw IllegalStateException("ResponseParser is not configured")
        return activeParser.parse(text, T::class)
    }

    inline fun <reified T : Any> parsedSafe(): T? {
        return try {
            parser?.parseSafe(text, T::class)
        } catch (_: Throwable) {
            null
        }
    }
}

open class Requests(
    var baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build(),
    var defaultHeaders: Map<String, String> = mapOf("user-agent" to "Mozilla/5.0"),
    var defaultReferer: String? = null,
    var defaultData: Map<String, String> = emptyMap(),
    var defaultCookies: Map<String, String> = emptyMap(),
    var defaultCacheTime: Int = 0,
    var defaultCacheTimeUnit: TimeUnit = TimeUnit.MINUTES,
    var defaultTimeOut: Long = 20L,
    var responseParser: ResponseParser? = null
) {
    companion object {
        suspend inline fun Call.await(): Response {
            return suspendCancellableCoroutine { continuation ->
                enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        if (continuation.isActive) {
                            continuation.resume(response)
                        } else {
                            response.close()
                        }
                    }
                })
                continuation.invokeOnCancellation {
                    runCatching { cancel() }
                }
            }
        }
    }

    suspend fun get(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "GET", url, headers, referer, params, cookies, null, null, null, null,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun post(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "POST", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun head(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "HEAD", url, headers, referer, params, cookies, null, null, null, null,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun put(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "PUT", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun delete(
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = defaultData,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse = custom(
        "DELETE", url, headers, referer, params, cookies, data, files, json, requestBody,
        allowRedirects, cacheTime, cacheUnit, timeout, interceptor, verify, responseParser
    )

    suspend fun custom(
        method: String,
        url: String,
        headers: Map<String, String> = mapOf(),
        referer: String? = null,
        params: Map<String, String> = mapOf(),
        cookies: Map<String, String> = mapOf(),
        data: Map<String, String>? = null,
        files: List<NiceFile>? = null,
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        cacheTime: Int = defaultCacheTime,
        cacheUnit: TimeUnit = defaultCacheTimeUnit,
        timeout: Long = defaultTimeOut,
        interceptor: Interceptor? = null,
        verify: Boolean = true,
        responseParser: ResponseParser? = this.responseParser
    ): NiceResponse {
        if (!MediaDomainUtils.isSafeHttpUrl(url)) {
            throw SecurityException("Blocked non-HTTP(S) request from plugin")
        }

        val parsedUrl = url.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid URL: $url")
        val finalUrl = if (params.isEmpty()) {
            parsedUrl
        } else {
            parsedUrl.newBuilder().apply {
                params.forEach { (k, v) -> addQueryParameter(k, v) }
            }.build()
        }

        val resolvedBody: RequestBody? = when {
            requestBody != null -> requestBody
            json != null -> {
                val jsonText = when (json) {
                    is String -> json
                    else -> responseParser?.writeValueAsString(json) ?: json.toString()
                }
                jsonText.toRequestBody(RequestBodyTypes.JSON.toMediaTypeOrNull())
            }
            !files.isNullOrEmpty() -> {
                MultipartBody.Builder().setType(MultipartBody.FORM).apply {
                    data?.forEach { (k, v) -> addFormDataPart(k, v) }
                    files.forEach { file ->
                        addFormDataPart(
                            file.name,
                            file.fileName,
                            file.bytes.toRequestBody(file.contentType?.toMediaTypeOrNull())
                        )
                    }
                }.build()
            }
            method in setOf("POST", "PUT", "PATCH") -> {
                FormBody.Builder().apply {
                    data?.forEach { (k, v) -> add(k, v) }
                }.build()
            }
            else -> null
        }

        val mergedHeaders = linkedMapOf<String, String>()
        defaultHeaders.forEach { (k, v) -> mergedHeaders[k] = v }
        val activeReferer = referer ?: defaultReferer
        if (!activeReferer.isNullOrBlank()) {
            mergedHeaders["Referer"] = activeReferer
        }
        headers.forEach { (k, v) -> mergedHeaders[k] = v }

        val mergedCookies = linkedMapOf<String, String>()
        mergedCookies.putAll(defaultCookies)
        mergedCookies.putAll(cookies)
        if (mergedCookies.isNotEmpty()) {
            val cookieLine = mergedCookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
            mergedHeaders["Cookie"] = cookieLine
        }

        val reqBuilder = Request.Builder()
            .url(finalUrl)
            .method(method.uppercase(), resolvedBody)
        mergedHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

        val effectiveTimeout = timeout.coerceIn(5L, 60L)
        val clientBuilder = baseClient.newBuilder()
            .followRedirects(allowRedirects)
            .followSslRedirects(allowRedirects)
            .connectTimeout(effectiveTimeout, TimeUnit.SECONDS)
            .readTimeout(effectiveTimeout, TimeUnit.SECONDS)
            .writeTimeout(effectiveTimeout, TimeUnit.SECONDS)

        if (interceptor != null) {
            clientBuilder.addInterceptor(interceptor)
        }
        // Note: verify=false is intentionally NOT disabling system TLS trust verification
        // to protect users against MitM attacks on untrusted networks.
        val response = clientBuilder.build().newCall(reqBuilder.build()).await()
        return NiceResponse(response, responseParser)
    }
}
