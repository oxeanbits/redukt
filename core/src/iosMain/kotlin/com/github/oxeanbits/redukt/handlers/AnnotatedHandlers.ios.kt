package com.github.oxeanbits.redukt.handlers

internal actual fun missingReducerHandler(target: Any): AnnotatedReducerHandler =
    DeferredReducerHandler(target::class)

internal actual fun missingMiddlewareHandler(target: Any): AnnotatedMiddlewareHandler =
    DeferredMiddlewareHandler(target::class)
