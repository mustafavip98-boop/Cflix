package com.lagradost.api

import com.ciflix.app.domain.util.MediaDomainUtils

object Log {
    @JvmStatic
    fun i(tag: String, message: String) {
        val safe = MediaDomainUtils.redactSensitiveData(message)
        runCatching { android.util.Log.i(tag, safe) }
    }

    @JvmStatic
    fun d(tag: String, message: String) {
        val safe = MediaDomainUtils.redactSensitiveData(message)
        runCatching { android.util.Log.d(tag, safe) }
    }

    @JvmStatic
    fun w(tag: String, message: String) {
        val safe = MediaDomainUtils.redactSensitiveData(message)
        runCatching { android.util.Log.w(tag, safe) }
    }

    @JvmStatic
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val safeMsg = MediaDomainUtils.redactSensitiveData(message)
        runCatching {
            if (throwable != null) {
                android.util.Log.e(tag, safeMsg, throwable)
            } else {
                android.util.Log.e(tag, safeMsg)
            }
        }
    }
}
