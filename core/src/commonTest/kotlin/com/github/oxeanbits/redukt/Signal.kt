package com.github.oxeanbits.redukt

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalAtomicApi::class)
class Signal(count: Int) {
    private val remaining = AtomicInt(count)
    private val done = CompletableDeferred<Unit>()

    init {
        if (count <= 0) done.complete(Unit)
    }

    fun countDown() {
        if (remaining.decrementAndFetch() <= 0) done.complete(Unit)
    }

    fun await(timeout: Duration = 10.seconds) = runBlocking {
        withTimeout(timeout) { done.await() }
    }
}

fun sleep(duration: Duration) = runBlocking { delay(duration) }
