package com.github.oxeanbits.redukt.utils

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalAtomicApi::class)
class ConcurrentCollection<E> : AbstractMutableCollection<E>() {
    private val snapshot = AtomicReference<List<E>>(emptyList())

    override val size: Int get() = snapshot.load().size

    override fun isEmpty(): Boolean = snapshot.load().isEmpty()

    override fun contains(element: E): Boolean = snapshot.load().contains(element)

    override fun add(element: E): Boolean = update { list -> list.add(element) }

    override fun addAll(elements: Collection<E>): Boolean = update { list -> list.addAll(elements) }

    override fun remove(element: E): Boolean = update { list -> list.remove(element) }

    override fun clear() = update { list -> list.clear() }

    fun toList(): List<E> = snapshot.load()

    override fun iterator(): MutableIterator<E> = object : MutableIterator<E> {
        private val delegate = snapshot.load().iterator()
        private var hasLast = false
        private var last: E? = null

        override fun hasNext(): Boolean = delegate.hasNext()

        override fun next(): E = delegate.next().also {
            last = it
            hasLast = true
        }

        override fun remove() {
            check(hasLast) { "next() must be called before remove()" }
            @Suppress("UNCHECKED_CAST")
            this@ConcurrentCollection.remove(last as E)
            hasLast = false
            last = null
        }
    }

    private inline fun <R> update(transform: (ArrayList<E>) -> R): R {
        while (true) {
            val current = snapshot.load()
            val next = ArrayList(current)
            val result = transform(next)
            if (snapshot.compareAndSet(current, next)) return result
        }
    }
}
