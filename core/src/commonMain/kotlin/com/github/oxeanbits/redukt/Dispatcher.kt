package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

class Dispatcher(val processNewAction: (Action<*>) -> Unit) {
    companion object {
        val MAX_ACTIONS = 1000
    }

    private val actionQueue = Channel<Action<*>>(MAX_ACTIONS)
    private val scope = CoroutineScope(Dispatchers.IO.limitedParallelism(1, "redukt-dispatcher"))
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
    }
}
