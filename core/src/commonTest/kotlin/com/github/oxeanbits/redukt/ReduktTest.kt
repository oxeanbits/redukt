package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.middlewares.Middleware
import com.github.oxeanbits.redukt.reducers.Reducer
import com.github.oxeanbits.redukt.utils.ConcurrentCollection
import kotlin.test.Test
import kotlin.test.assertEquals

class ReduktTest {
    @Test
    fun initialState() {
        val redukt = Redukt("initial")
        assertEquals("initial", redukt.state)
        assertEquals(0, redukt.reducers.size)
        redukt.stop()
    }

    @Test
    fun afterAddReducer() {
        val redukt = Redukt("")
        val reducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = state
        }
        redukt.reducers["reducer"] = reducer
        assertEquals(1, redukt.reducers.size)
        assertEquals(reducer, redukt.reducers.values.first())
        redukt.stop()
    }

    @Test
    fun afterDispatch() {
        val redukt = Redukt("initial")
        val reducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        redukt.reducers["reducer"] = reducer
        assertEquals("initial", redukt.state)
        redukt.dispatch(Action("action", "new state"), false)
        assertEquals("new state", redukt.state)
        redukt.dispatch(Action("action", "another state"), false)
        assertEquals("another state", redukt.state)
        redukt.stop()
    }

    @Test
    fun afterDispatchWithTwoReducers() {
        val redukt = Redukt("initial")
        val changerReducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        val upperCaseReducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = state.uppercase()
        }
        redukt.reducers["changerReducer"] = changerReducer
        redukt.reducers["upperCaseReducer"] = upperCaseReducer
        assertEquals("initial", redukt.state)
        redukt.dispatch(Action("action", "new state"), false)
        assertEquals("NEW STATE", redukt.state)
        redukt.dispatch(Action("action", "another state"), false)
        assertEquals("ANOTHER STATE", redukt.state)
        redukt.stop()
    }

    @Test
    fun afterDispatchTooManyActions() {
        val redukt = Redukt("initial")
        val changerReducer = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        redukt.reducers["changerReducer"] = changerReducer
        for (pos in 1 until 101) {
            redukt.dispatch(Action("action", "new state $pos"), false)
        }
        assertEquals("new state 100", redukt.state)
        redukt.stop()
    }

    @Test
    fun reducersRunInRegistrationOrder() {
        val redukt = Redukt("")
        redukt.reducers["a"] = appender("a")
        redukt.reducers["b"] = appender("b")
        redukt.reducers["c"] = appender("c")

        redukt.dispatch(Action<Any>("action"), false)

        assertEquals("abc", redukt.state)
        redukt.stop()
    }

    @Test
    fun registeringAnExistingKeyAgainMovesTheReducerToTheEnd() {
        val redukt = Redukt("")
        redukt.reducers["a"] = appender("a")
        redukt.reducers["b"] = appender("b")
        redukt.reducers["a"] = appender("A")

        redukt.dispatch(Action<Any>("action"), false)

        assertEquals("bA", redukt.state)
        redukt.stop()
    }

    @Test
    fun middlewaresSeeTheStateBeforeAndAfterTheReducers() {
        val redukt = Redukt("initial")
        val seen = ConcurrentCollection<String>()
        redukt.reducers["changer"] = object : Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }
        redukt.middlewares["recorder"] = object : Middleware<String> {
            override fun before(state: String, action: Action<*>) {
                seen.add("before:$state")
            }

            override fun after(state: String, action: Action<*>) {
                seen.add("after:$state")
            }
        }

        redukt.dispatch(Action("action", "new state"), false)

        assertEquals(listOf("before:initial", "after:new state"), seen.toList())
        redukt.stop()
    }

    private fun appender(suffix: String) = object : Reducer<String> {
        override fun reduce(state: String, action: Action<*>) = state + suffix
    }
}
