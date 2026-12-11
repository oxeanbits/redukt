package com.github.oxeanbits.redukt

import android.util.Log
import kotlinx.coroutines.CloseableCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

fun <T> Collection<T>.parallelFor(call: (T) -> Unit) {
    if (this.isEmpty()) return

    this.parallelStream().forEach { call(it) }
}

fun debug(msg: String) {
    Log.d("Redukt", msg)
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun newEventLoopDispatcher(): CloseableCoroutineDispatcher =
    Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "redukt-dispatcher").apply { isDaemon = true }
    }.asCoroutineDispatcher()
