package com.github.oxeanbits.redukt.handlers

import com.github.oxeanbits.redukt.actions.Action
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.reflect.KClass

interface AnnotatedReducerHandler {
    fun reduce(target: Any, state: Any?, action: Action<*>): Any?
}

interface AnnotatedMiddlewareHandler {
    fun before(target: Any, state: Any?, action: Action<*>)

    fun after(target: Any, state: Any?, action: Action<*>)
}

@OptIn(ExperimentalAtomicApi::class)
object AnnotatedHandlerRegistry {
    private val reducers = AtomicReference<Map<KClass<*>, AnnotatedReducerHandler>>(emptyMap())
    private val middlewares = AtomicReference<Map<KClass<*>, AnnotatedMiddlewareHandler>>(emptyMap())

    fun register(type: KClass<*>, handler: AnnotatedReducerHandler) = reducers.put(type, handler)

    fun register(type: KClass<*>, handler: AnnotatedMiddlewareHandler) = middlewares.put(type, handler)

    fun reducerHandler(type: KClass<*>): AnnotatedReducerHandler? = reducers.load()[type]

    fun middlewareHandler(type: KClass<*>): AnnotatedMiddlewareHandler? = middlewares.load()[type]

    private fun <V> AtomicReference<Map<KClass<*>, V>>.put(type: KClass<*>, handler: V) {
        while (true) {
            val current = load()
            if (compareAndSet(current, current + (type to handler))) return
        }
    }
}

internal fun annotatedReducerHandler(target: Any): AnnotatedReducerHandler =
    AnnotatedHandlerRegistry.reducerHandler(target::class) ?: missingReducerHandler(target)

internal fun annotatedMiddlewareHandler(target: Any): AnnotatedMiddlewareHandler =
    AnnotatedHandlerRegistry.middlewareHandler(target::class) ?: missingMiddlewareHandler(target)

internal expect fun missingReducerHandler(target: Any): AnnotatedReducerHandler

internal expect fun missingMiddlewareHandler(target: Any): AnnotatedMiddlewareHandler

internal class DeferredReducerHandler(private val type: KClass<*>) : AnnotatedReducerHandler {
    override fun reduce(target: Any, state: Any?, action: Action<*>): Any? =
        (AnnotatedHandlerRegistry.reducerHandler(type) ?: missingHandler(type))
            .reduce(target, state, action)
}

internal class DeferredMiddlewareHandler(private val type: KClass<*>) : AnnotatedMiddlewareHandler {
    override fun before(target: Any, state: Any?, action: Action<*>) =
        (AnnotatedHandlerRegistry.middlewareHandler(type) ?: missingHandler(type))
            .before(target, state, action)

    override fun after(target: Any, state: Any?, action: Action<*>) =
        (AnnotatedHandlerRegistry.middlewareHandler(type) ?: missingHandler(type))
            .after(target, state, action)
}

private fun missingHandler(type: KClass<*>): Nothing = throw IllegalStateException(
    "No handler was generated for ${type.qualifiedName}. Apply the redukt-ksp processor " +
        "and call the generated install() before dispatching actions."
)
