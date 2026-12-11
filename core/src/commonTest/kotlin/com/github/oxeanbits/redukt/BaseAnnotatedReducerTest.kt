package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.actions.Reduce
import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BaseAnnotatedReducerTest {

    @BeforeTest
    fun setup() {
        installGeneratedHandlers()
    }
    @Test
    fun whenUseValidBaseReducer() {
        val redukt = Redukt("initial")
        redukt.reducers["validReducer"] = ValidReducer()

        redukt.dispatch(Action("valid", "new state"), false)

        assertEquals("new state", redukt.state)
        redukt.stop()
    }

    @Test
    fun whenUseValidBaseReducerExecuteTwice() {
        val redukt = Redukt("initial")
        redukt.reducers["validReducer"] = ValidReducer()

        redukt.dispatch(Action("valid", "new state"), false)
        redukt.dispatch(Action("valid", "new state2"), false)

        assertEquals("new state2", redukt.state)
        redukt.stop()
    }

    @Test
    fun whenUseInvalidBaseReducer() {
        val redukt = Redukt("initial")
        redukt.reducers["validReducer"] = ValidReducer()

        redukt.dispatch(Action("invalid", "new state"), false)

        assertEquals("initial", redukt.state)
        redukt.stop()
    }

    @Test
    fun afterDispatchWithTwoReducers() {
        val redukt = Redukt("initial")
        redukt.reducers["validReducer"] = ValidReducer()
        redukt.reducers["upperReducer"] = UpperCaseReducer()
        assertEquals("initial", redukt.state)
        redukt.dispatch(Action("valid", "new state"), false)
        assertEquals("NEW STATE", redukt.state)
        redukt.dispatch(Action("valid", "another state"), false)
        assertEquals("ANOTHER STATE", redukt.state)
        redukt.stop()
    }

    @Test
    fun afterDispatchTooManyActions() {
        val redukt = Redukt("initial")
        redukt.reducers["validReducer"] = ValidReducer()
        for(pos in 1 until 1001) {
            redukt.dispatch(Action("valid", "new state $pos"), false)
        }
        assertEquals("new state 1000", redukt.state)
        redukt.stop()
    }

    @Test
    fun invalidReturnParameter() {
        val redukt = Redukt("initial")
        redukt.reducers["invalidReturnReducer"] = InvalidReturnReducer()

        redukt.dispatch(Action("valid", "new state"), false)

        assertEquals("initial", redukt.state)
        redukt.stop()
    }


    inner class ValidReducer : BaseAnnotatedReducer<String>() {
        @Reduce("valid")
        fun testBaseReducer(state: String, payload: String): String {
            return payload
        }
    }

    inner class UpperCaseReducer : BaseAnnotatedReducer<String>() {
        @Reduce("valid")
        fun testBaseReducer(state: String, payload: String): String {
            return payload.uppercase()
        }
    }

    inner class InvalidReturnReducer : BaseAnnotatedReducer<String>() {
        @Reduce("invalid")
        fun testBaseReducer(state: String, payload: String): Int {
            return 1
        }
    }
}