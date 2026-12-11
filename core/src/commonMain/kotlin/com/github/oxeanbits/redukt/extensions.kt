package com.github.oxeanbits.redukt

expect fun <T> Collection<T>.parallelFor(call: (T) -> Unit)

expect fun debug(msg: String)
