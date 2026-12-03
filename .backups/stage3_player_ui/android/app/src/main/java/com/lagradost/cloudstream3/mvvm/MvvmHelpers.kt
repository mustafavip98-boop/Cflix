package com.lagradost.cloudstream3.mvvm

import com.lagradost.api.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed class Resource<out T> {
    data class Success<out T>(val value: T) : Resource<T>()
    data class Failure(
        val isNetworkError: Boolean,
        val errorCode: Int?,
        val errorResponse: Any?,
        val errorString: String
    ) : Resource<Nothing>()
    data object Loading : Resource<Nothing>()
}

fun logError(throwable: Throwable) {
    Log.e("CloudStreamCompat", throwable.message ?: throwable.javaClass.simpleName, throwable)
}

fun CoroutineScope.launchSafe(block: suspend CoroutineScope.() -> Unit): Job {
    return launch {
        try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logError(t)
        }
    }
}

suspend fun <T> safeApiCall(apiCall: suspend () -> T): Resource<T> {
    return try {
        Resource.Success(apiCall())
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        logError(t)
        Resource.Failure(true, null, null, t.message ?: "Unknown error")
    }
}
