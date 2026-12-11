package com.github.oxeanbits.redukt.utils

import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class ConcurrentCollectionConcurrencyTest {
    @Test
    fun concurrentAddsAreNotLost() {
        val collection = ConcurrentCollection<Int>()
        val threads = 8
        val perThread = 500
        val start = CountDownLatch(1)

        (0 until threads).map {
            thread {
                start.await()
                for (i in 0 until perThread) collection.add(i)
            }
        }.also { start.countDown() }.forEach { it.join() }

        assertEquals(threads * perThread, collection.size)
    }
}
