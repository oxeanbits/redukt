package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.generated.ReduktHandlers

actual fun installGeneratedHandlers() {
    ReduktHandlers.install()
}

actual val usesGeneratedHandlers = true
