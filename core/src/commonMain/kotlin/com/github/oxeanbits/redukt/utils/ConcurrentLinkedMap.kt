package com.github.oxeanbits.redukt.utils

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

fun <T> createLinkedMap(): ConcurrentLinkedMap<T> = ConcurrentLinkedMap()

@OptIn(ExperimentalAtomicApi::class)
class ConcurrentLinkedMap<V> : AbstractMutableMap<String, V>() {
    private val snapshot = AtomicReference<Map<String, V>>(emptyMap())

    override val size: Int get() = snapshot.load().size

    override fun isEmpty(): Boolean = snapshot.load().isEmpty()

    override fun containsKey(key: String): Boolean = snapshot.load().containsKey(key)

    override fun containsValue(value: V): Boolean = snapshot.load().containsValue(value)

    override fun get(key: String): V? = snapshot.load()[key]

    override fun put(key: String, value: V): V? = update { map ->
        val previous = map.remove(key)
        map[key] = value
        previous
    }

    override fun putAll(from: Map<out String, V>) = update { map ->
        from.forEach { (key, value) ->
            map.remove(key)
            map[key] = value
        }
    }

    override fun remove(key: String): V? = update { map -> map.remove(key) }

    override fun clear() = update { map -> map.clear() }

    override val entries: MutableSet<MutableMap.MutableEntry<String, V>> = EntrySet()

    private inline fun <R> update(transform: (LinkedHashMap<String, V>) -> R): R {
        while (true) {
            val current = snapshot.load()
            val next = LinkedHashMap(current)
            val result = transform(next)
            if (snapshot.compareAndSet(current, next)) return result
        }
    }

    private inner class EntrySet : AbstractMutableSet<MutableMap.MutableEntry<String, V>>() {
        override val size: Int get() = this@ConcurrentLinkedMap.size

        override fun add(element: MutableMap.MutableEntry<String, V>): Boolean =
            throw UnsupportedOperationException("Use put to add entries")

        override fun iterator(): MutableIterator<MutableMap.MutableEntry<String, V>> =
            object : MutableIterator<MutableMap.MutableEntry<String, V>> {
                private val delegate = snapshot.load().entries.iterator()
                private var last: Map.Entry<String, V>? = null

                override fun hasNext(): Boolean = delegate.hasNext()

                override fun next(): MutableMap.MutableEntry<String, V> {
                    val entry = delegate.next()
                    last = entry
                    return Entry(entry.key, entry.value)
                }

                override fun remove() {
                    val entry = checkNotNull(last) { "next() must be called before remove()" }
                    this@ConcurrentLinkedMap.remove(entry.key)
                    last = null
                }
            }
    }

    private inner class Entry(override val key: String, override var value: V) :
        MutableMap.MutableEntry<String, V> {

        override fun setValue(newValue: V): V {
            val previous = value
            put(key, newValue)
            value = newValue
            return previous
        }

        override fun equals(other: Any?): Boolean =
            other is Map.Entry<*, *> && other.key == key && other.value == value

        override fun hashCode(): Int = key.hashCode() xor value.hashCode()

        override fun toString(): String = "$key=$value"
    }
}
