package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Reduce
import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

class ReflectionReducerValidationTest {
    @Test
    fun invalidArgumentException() {
        val redukt = Redukt("initial")
        try {
            redukt.reducers["invalidArgumentReducer"] = InvalidArgumentReducer()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is IllegalArgumentException)
        }
    }

    @Test
    fun invalidParameterException() {
        val redukt = Redukt("initial")
        try {
            redukt.reducers["invalidParameterReducer"] = InvalidParameterReducer()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is IllegalArgumentException)
        } finally {
            redukt.stop()
        }
    }

    @Test
    fun invalidReturnParameterException() {
        val redukt = Redukt("initial")
        try {
            redukt.reducers["voidReturnReducer"] = VoidReturnReducer()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is IllegalArgumentException)
        } finally {
            redukt.stop()
        }
    }

    inner class InvalidArgumentReducer : BaseAnnotatedReducer<String>() {
        @Reduce("")
        fun testBaseReducer(state: String, payload: String): String {
            return payload
        }
    }

    inner class InvalidParameterReducer : BaseAnnotatedReducer<String>() {
        @Reduce("invalid")
        fun testBaseReducer(): String {
            return ""
        }
    }

    inner class VoidReturnReducer : BaseAnnotatedReducer<String>() {
        @Reduce("invalid")
        fun testBaseReducer(state: String, payload: String) { }
    }
}