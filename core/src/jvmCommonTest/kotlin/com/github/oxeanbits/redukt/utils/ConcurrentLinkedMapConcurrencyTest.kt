package com.github.oxeanbits.redukt.utils

import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class ConcurrentLinkedMapConcurrencyTest {
    @Test
    fun concurrentWritesAreNotLost() {
        val map = createLinkedMap<Int>()
        val threads = 8
        val perThread = 500
        val start = CountDownLatch(1)

        (0 until threads).map { t ->
            thread {
                start.await()
                for (i in 0 until perThread) map["$t-$i"] = i
            }
        }.also { start.countDown() }.forEach { it.join() }

        assertEquals(threads * perThread, map.size)
    }
}
