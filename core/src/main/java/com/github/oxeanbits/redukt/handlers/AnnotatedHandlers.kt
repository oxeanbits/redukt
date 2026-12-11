package com.github.oxeanbits.redukt.handlers

import com.github.oxeanbits.redukt.actions.Action

internal interface AnnotatedReducerHandler {
    fun reduce(target: Any, state: Any?, action: Action<*>): Any?
}

internal interface AnnotatedMiddlewareHandler {
    fun before(target: Any, state: Any?, action: Action<*>)

    fun after(target: Any, state: Any?, action: Action<*>)
}

internal fun annotatedReducerHandler(target: Any): AnnotatedReducerHandler =
    ReflectionReducerHandler(target.javaClass)

internal fun annotatedMiddlewareHandler(target: Any): AnnotatedMiddlewareHandler =
    ReflectionMiddlewareHandler(target.javaClass)
