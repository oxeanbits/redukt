package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.middlewares.DebugMiddleware
import com.github.oxeanbits.redukt.middlewares.Middleware
import com.github.oxeanbits.redukt.reducers.Reducer
import com.github.oxeanbits.redukt.states.StateListener
import com.github.oxeanbits.redukt.utils.ConcurrentCollection
import com.github.oxeanbits.redukt.utils.createLinkedMap
import kotlin.concurrent.Volatile
import kotlin.time.measureTime

class Redukt<T>(state: T, val debug: Boolean = false) {
    @Volatile
    var state = state
        private set
    val reducers = createLinkedMap<Reducer<T>>()
    val middlewares = createLinkedMap<Middleware<T>>()
    val listeners = ConcurrentCollection<StateListener<T>>()
    private val dispatcher = Dispatcher { reduce(it) }

    init {
        addDebugMiddleware()
        start()
    }

    fun dispatch(action: Action<*>, async: Boolean = true) {
        if (async) dispatcher.dispatch(action)
        else reduce(action)
    }

    private fun start() {
        dispatcher.start()
    }

    fun stop() {
        dispatcher.stop()
    }

    private fun reduce(action: Action<*>) {
        val elapsed = measureTime {
            val oldState = state
            var tempState = state
            middlewares.values.toList().parallelFor { it.before(tempState, action) }
            reducers.values.toList().forEach { tempState = it.reduce(tempState, action) }
            state = tempState
            listeners.toList().parallelFor { notifyListeners(it, oldState) }
            middlewares.values.toList().parallelFor { it.after(tempState, action) }
        }
        log("<Redukt> has spent [${elapsed.inWholeMilliseconds} ms] with [${action.name}]")
    }

    private fun log(message: String) {
        if (debug) debug(message)
    }

    private fun notifyListeners(it: StateListener<T>, oldState: T) {
        if (it.hasChanged(state, oldState)) it.onChanged(state)
    }

    private fun addDebugMiddleware() {
        if (!debug) return

        val debugMiddleware = DebugMiddleware<T>()
        middlewares["com.github.oxeanbits.redukt.debugMiddleware"] = debugMiddleware
        listeners.add(debugMiddleware)
    }
}
