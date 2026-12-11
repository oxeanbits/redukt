package com.github.oxeanbits.redukt.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

class ConcurrentLinkedMapTest {

    @Test
    fun keepsInsertionOrder() {
        val map = createLinkedMap<Int>()

        map["c"] = 3
        map["a"] = 1
        map["b"] = 2

        assertEquals(listOf("c", "a", "b"), map.keys.toList())
        assertEquals(listOf(3, 1, 2), map.values.toList())
    }

    @Test
    fun putExistingKeyMovesItToTheEnd() {
        val map = createLinkedMap<Int>()
        map["a"] = 1
        map["b"] = 2

        val previous = map.put("a", 10)

        assertEquals(1, previous)
        assertEquals(listOf("b", "a"), map.keys.toList())
        assertEquals(10, map["a"])
    }

    @Test
    fun putAllKeepsTheOrderOfTheGivenMap() {
        val map = createLinkedMap<Int>()
        map["a"] = 1

        map.putAll(linkedMapOf("b" to 2, "a" to 3, "c" to 4))

        assertEquals(listOf("b", "a", "c"), map.keys.toList())
        assertEquals(3, map["a"])
    }

    @Test
    fun removeAndClear() {
        val map = createLinkedMap<Int>()
        map["a"] = 1
        map["b"] = 2

        assertEquals(1, map.remove("a"))
        assertNull(map.remove("a"))
        assertEquals(1, map.size)
        assertFalse(map.containsKey("a"))
        assertTrue(map.containsValue(2))

        map.clear()

        assertTrue(map.isEmpty())
    }

    @Test
    fun viewsWriteThroughToTheMap() {
        val map = createLinkedMap<Int>()
        map["a"] = 1
        map["b"] = 2
        map["c"] = 3

        map.keys.remove("a")
        map.values.remove(2)
        map.entries.first().setValue(30)

        assertEquals(mapOf("c" to 30), map.toMap())
    }

    @Test
    fun iterationIsASnapshot() {
        val map = createLinkedMap<Int>()
        map["a"] = 1
        map["b"] = 2

        val visited = mutableListOf<String>()
        for (key in map.keys) {
            visited.add(key)
            map["new-$key"] = 0
        }

        assertEquals(listOf("a", "b"), visited)
        assertEquals(4, map.size)
    }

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
