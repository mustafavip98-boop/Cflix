package com.lagradost.cloudstream3.utils

import android.os.Handler
import android.os.Looper
import com.lagradost.cloudstream3.mvvm.launchSafe
import com.lagradost.cloudstream3.mvvm.logError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

val workerDispatcher: CoroutineDispatcher = Dispatchers.IO

class AtomicMutableList<T>(
    private val backing: MutableList<T> = mutableListOf()
) : MutableList<T> by backing {
    inline fun <R> withLock(block: (MutableList<T>) -> R): R = synchronized(this) {
        block(this)
    }
}

object Coroutines {
    fun <T> T.main(work: suspend (T) -> Unit): Job {
        val value = this
        return CoroutineScope(Dispatchers.Main).launchSafe {
            work(value)
        }
    }

    fun <T> T.ioSafe(work: suspend CoroutineScope.(T) -> Unit): Job {
        val value = this
        return CoroutineScope(workerDispatcher).launchSafe {
            work(value)
        }
    }

    suspend fun <T, V> V.ioWorkSafe(work: suspend CoroutineScope.(V) -> T): T? {
        val value = this
        return withContext(workerDispatcher) {
            try {
                work(value)
            } catch (t: Throwable) {
                logError(t)
                null
            }
        }
    }

    suspend fun <T, V> V.ioWork(work: suspend CoroutineScope.(V) -> T): T {
        val value = this
        return withContext(workerDispatcher) {
            work(value)
        }
    }

    suspend fun <T, V> V.mainWork(work: suspend CoroutineScope.(V) -> T): T {
        val value = this
        return withContext(Dispatchers.Main) {
            work(value)
        }
    }

    fun runOnMainThread(work: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            work()
        } else {
            Handler(Looper.getMainLooper()).post(work)
        }
    }

    fun <T> atomicListOf(vararg items: T): AtomicMutableList<T> {
        return AtomicMutableList(items.toMutableList())
    }

    @Deprecated(
        message = "Use atomicListOf() instead.",
        replaceWith = ReplaceWith("atomicListOf(*items)")
    )
    fun <T> threadSafeListOf(vararg items: T): MutableList<T> = atomicListOf(*items)
}
