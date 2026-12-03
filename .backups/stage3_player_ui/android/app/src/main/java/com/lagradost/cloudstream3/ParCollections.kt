package com.lagradost.cloudstream3

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking

@Throws(CancellationException::class)
suspend fun <A, B> Iterable<A>.amap(f: suspend (A) -> B): List<B> = coroutineScope {
    ensureActive()
    map { a -> async { f(a) } }.awaitAll()
}

@Throws(CancellationException::class)
suspend fun <A, B> List<A>.amapIndexed(f: suspend (index: Int, A) -> B): List<B> = coroutineScope {
    ensureActive()
    mapIndexed { index, a -> async { f(index, a) } }.awaitAll()
}

@Deprecated(
    "Use amap instead",
    replaceWith = ReplaceWith("amap(f)", "com.lagradost.cloudstream3.amap"),
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <A, B> List<A>.apmap(f: suspend (A) -> B): List<B> = runBlocking {
    map { a -> async { f(a) } }.awaitAll()
}

@Deprecated(
    "Use amapIndexed instead",
    replaceWith = ReplaceWith("amapIndexed(f)", "com.lagradost.cloudstream3.amapIndexed"),
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <A, B> List<A>.apmapIndexed(f: suspend (index: Int, A) -> B): List<B> = runBlocking {
    mapIndexed { index, a -> async { f(index, a) } }.awaitAll()
}

@Deprecated(
    "Use runAllAsync instead",
    level = DeprecationLevel.ERROR
)
@Throws(CancellationException::class)
fun <R> argamap(vararg transforms: suspend () -> R): List<R?> = runBlocking {
    transforms.map { fn -> async { runCatching { fn() }.getOrNull() } }.awaitAll()
}

suspend fun <R> runAllAsync(vararg transforms: suspend () -> R): List<R?> = coroutineScope {
    transforms.map { fn -> async { runCatching { fn() }.getOrNull() } }.awaitAll()
}
