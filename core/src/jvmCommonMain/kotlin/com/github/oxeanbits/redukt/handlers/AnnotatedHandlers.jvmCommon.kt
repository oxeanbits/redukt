package com.github.oxeanbits.redukt.handlers

internal actual fun missingReducerHandler(target: Any): AnnotatedReducerHandler =
    ReflectionReducerHandler(target.javaClass)

internal actual fun missingMiddlewareHandler(target: Any): AnnotatedMiddlewareHandler =
    ReflectionMiddlewareHandler(target.javaClass)
