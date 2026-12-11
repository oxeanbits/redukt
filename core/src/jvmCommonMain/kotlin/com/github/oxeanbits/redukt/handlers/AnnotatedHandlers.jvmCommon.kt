package com.github.oxeanbits.redukt.handlers

internal actual fun annotatedReducerHandler(target: Any): AnnotatedReducerHandler =
    ReflectionReducerHandler(target.javaClass)

internal actual fun annotatedMiddlewareHandler(target: Any): AnnotatedMiddlewareHandler =
    ReflectionMiddlewareHandler(target.javaClass)
