package com.github.oxeanbits.redukt

actual fun <T> Collection<T>.parallelFor(call: (T) -> Unit) {
    if (this.isEmpty()) return

    this.parallelStream().forEach { call(it) }
}
