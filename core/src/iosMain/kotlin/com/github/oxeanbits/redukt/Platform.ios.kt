package com.github.oxeanbits.redukt

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.convert
import platform.Foundation.NSLog
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.dispatch_apply
import platform.darwin.dispatch_get_global_queue

@OptIn(ExperimentalForeignApi::class)
actual fun <T> Collection<T>.parallelFor(call: (T) -> Unit) {
    if (this.isEmpty()) return

    val items = this.toList()
    val queue = dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.convert(), 0u)
    dispatch_apply(items.size.convert(), queue) { index ->
        call(items[index.toInt()])
    }
}

actual fun debug(msg: String) {
    NSLog("Redukt: %@", msg)
}
