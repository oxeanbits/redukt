package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext

@OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
class Dispatcher(val processNewAction: (Action<*>) -> Unit) {
    companion object {
        val MAX_ACTIONS = 1000
    }

    private val actionQueue = Channel<Action<*>>(MAX_ACTIONS)
    private val eventLoopDispatcher = newSingleThreadContext("redukt-dispatcher")
    private val scope = CoroutineScope(eventLoopDispatcher)
    private var eventLoop: Job? = null

    fun dispatch(action: Action<*>) {
        if (actionQueue.trySend(action).isFailure)
            throw IllegalStateException("Dispatcher receive more than $MAX_ACTIONS")
    }

    fun start() {
        if (eventLoop != null) return
        eventLoop = scope.launch {
            for (action in actionQueue) processNewAction(action)
        }
    }

    fun stop() {
        eventLoop?.cancel()
        eventLoopDispatcher.close()
    }
}
