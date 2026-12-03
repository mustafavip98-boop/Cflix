package com.lagradost.cloudstream3.network

import com.lagradost.cloudstream3.USER_AGENT
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Compatibility OkHttp Interceptor matching CloudStream's CloudflareKiller class signature.
 * Preserves TLS verification and attaches standard browser User-Agent headers without
 * embedding third-party credential or authentication bypass logic.
 */
class CloudflareKiller : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val req = if (original.header("User-Agent").isNullOrBlank()) {
            original.newBuilder()
                .header("User-Agent", USER_AGENT)
                .build()
        } else {
            original
        }
        return chain.proceed(req)
    }
}
