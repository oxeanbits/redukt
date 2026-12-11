package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.reducers.Reducer
import com.github.oxeanbits.redukt.states.StateListener
import com.github.oxeanbits.redukt.utils.ConcurrentCollection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

class DispatcherTest {
    @Test
    fun afterDispatchTooManyActionsAsync() {
        val actionsCount = Dispatcher.MAX_ACTIONS - 1
        val redukt = Redukt("initial")
        val changerReducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        val signal = Signal(actionsCount)
        val listener = object : StateListener<String> {
            override fun hasChanged(newState: String, oldState: String) = true
            override fun onChanged(state: String) {
                signal.countDown()
            }
        }
        redukt.reducers["changerReducer"] = changerReducer
        redukt.listeners.add(listener)
        for (pos in 0 until actionsCount) {
            redukt.dispatch(Action("action", "new state $pos"))
        }
        signal.await()
        assertEquals("new state ${actionsCount - 1}", redukt.state)
        redukt.stop()
    }

    @Test
    fun afterDispatchMoreActionsThanIsAllowed() {
        val actionsCount = Dispatcher.MAX_ACTIONS * 10
        val redukt = Redukt("initial")
        val changerReducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        redukt.reducers["changerReducer"] = changerReducer
        assertFailsWith<IllegalStateException> {
            for (pos in 0 until actionsCount) redukt.dispatch(Action("action", ""))
        }
        redukt.stop()
    }

    @Test
    fun dispatchWithTooManyListeners() {
        val listenersCount = 1001
        val signal = Signal(listenersCount)
        val redukt = Redukt("initial")
        val changerReducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        for (pos in 0 until listenersCount) {
            val listener = object : StateListener<String> {
                override fun hasChanged(newState: String, oldState: String) = true
                override fun onChanged(state: String) {
                    signal.countDown()
                }
            }
            redukt.listeners.add(listener)
        }
        redukt.reducers["changerReducer"] = changerReducer
        redukt.dispatch(Action("action", "new state"))
        signal.await()
        assertEquals("new state", redukt.state)
        redukt.stop()
    }

    @Test
    fun processesAsyncActionsInDispatchOrder() {
        val processed = ConcurrentCollection<Int>()
        val signal = Signal(100)
        val dispatcher = Dispatcher {
            processed.add(it.payload as Int)
            signal.countDown()
        }
        dispatcher.start()

        for (pos in 0 until 100) dispatcher.dispatch(Action("action", pos))

        signal.await()
        assertEquals((0 until 100).toList(), processed.toList())
        dispatcher.stop()
    }

    @Test
    fun stopsProcessingAfterStop() {
        val processed = ConcurrentCollection<String>()
        val first = Signal(1)
        val dispatcher = Dispatcher {
            processed.add(it.name)
            first.countDown()
        }
        dispatcher.start()
        dispatcher.dispatch(Action<Any>("first"))
        first.await()

        dispatcher.stop()
        dispatcher.dispatch(Action<Any>("second"))
        sleep(200.milliseconds)

        assertEquals(listOf("first"), processed.toList())
    }

    @Test
    fun startTwiceKeepsASingleEventLoop() {
        val processed = ConcurrentCollection<Int>()
        val signal = Signal(50)
        val dispatcher = Dispatcher {
            processed.add(it.payload as Int)
            signal.countDown()
        }
        dispatcher.start()
        dispatcher.start()

        for (pos in 0 until 50) dispatcher.dispatch(Action("action", pos))

        signal.await()
        assertEquals((0 until 50).toList(), processed.toList())
        dispatcher.stop()
    }
}
