package com.github.oxeanbits.redukt.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConcurrentCollectionTest {

    @Test
    fun addRemoveAndClear() {
        val collection = ConcurrentCollection<String>()

        collection.add("a")
        collection.add("b")
        collection.add("a")

        assertEquals(listOf("a", "b", "a"), collection.toList())
        assertTrue(collection.remove("a"))
        assertEquals(listOf("b", "a"), collection.toList())
        assertFalse(collection.remove("z"))

        collection.clear()

        assertTrue(collection.isEmpty())
    }

    @Test
    fun iteratorRemoveWritesThrough() {
        val collection = ConcurrentCollection<String>()
        collection.addAll(listOf("a", "b", "c"))

        val iterator = collection.iterator()
        iterator.next()
        iterator.next()
        iterator.remove()

        assertEquals(listOf("a", "c"), collection.toList())
    }

    @Test
    fun iterationIsASnapshot() {
        val collection = ConcurrentCollection<String>()
        collection.addAll(listOf("a", "b"))

        val visited = mutableListOf<String>()
        for (item in collection) {
            visited.add(item)
            collection.remove(item)
            collection.add("new-$item")
        }

        assertEquals(listOf("a", "b"), visited)
        assertEquals(listOf("new-a", "new-b"), collection.toList())
    }
}
