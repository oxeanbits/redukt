package com.github.oxeanbits.redukt.middlewares

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.handlers.annotatedMiddlewareHandler

abstract class BaseAnnotatedMiddleware<T> : Middleware<T> {

    private val handler = annotatedMiddlewareHandler(this)

    final override fun before(state: T, action: Action<*>) {
        if (!canExecute(state)) return

        handler.before(this, state, action)
    }

    final override fun after(state: T, action: Action<*>) {
        if (!canExecute(state)) return

        handler.after(this, state, action)
    }

    open fun canExecute(state: T): Boolean = true
}
