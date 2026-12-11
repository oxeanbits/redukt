package com.github.oxeanbits.redukt.reducers

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.handlers.annotatedReducerHandler

abstract class BaseAnnotatedReducer<T> : Reducer<T> {

    private val handler = annotatedReducerHandler(this)

    @Suppress("UNCHECKED_CAST")
    override fun reduce(state: T, action: Action<*>): T = handler.reduce(this, state, action) as T
}
