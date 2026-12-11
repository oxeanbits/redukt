package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.middlewares.AfterAction
import com.github.oxeanbits.redukt.middlewares.AfterActions
import com.github.oxeanbits.redukt.middlewares.BaseAnnotatedMiddleware
import com.github.oxeanbits.redukt.middlewares.BeforeAction
import com.github.oxeanbits.redukt.middlewares.BeforeActions
import java.security.InvalidParameterException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

class ReflectionMiddlewareValidationTest {
    private lateinit var redukt: Redukt<String>

    @BeforeTest
    fun setup() {
        redukt = Redukt("initial")
    }

    @AfterTest
    fun close() {
        redukt.stop()
    }

    @Test
    fun invalidBeforeActionException() {
        try {
            redukt.middlewares["invalidBeforeAction"] = InvalidBeforeAction()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is IllegalArgumentException)
        }
    }

    @Test
    fun invalidBeforeActionMethodsException() {
        try {
            redukt.middlewares["invalidBeforeActionMethods"] = InvalidBeforeActionMethods()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is InvalidParameterException)
        }
    }

    @Test
    fun invalidAfterActionException() {
        try {
            redukt.middlewares["invalidAfterAction"] = InvalidAfterAction()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is IllegalArgumentException)
        }
    }

    @Test
    fun invalidAfterActionMethodsException() {
        try {
            redukt.middlewares["invalidAfterActionMethods"] = InvalidAfterActionMethods()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is InvalidParameterException)
        }
    }

    @Test
    fun invalidAfterActionsMethodsException() {
        try {
            redukt.middlewares["invalidAfterActionsMethods"] = InvalidAfterActionsMethods()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is InvalidParameterException)
        }
    }

    @Test
    fun invalidBeforeActionsMethodsException() {
        try {
            redukt.middlewares["invalidBeforeActionsMethods"] = InvalidBeforeActionsMethods()
            fail("Expected an exception")
        } catch (ex: Exception) {
            assertTrue(ex is InvalidParameterException)
        }
    }

    inner class InvalidBeforeAction : BaseAnnotatedMiddleware<String>() {
        @BeforeAction("")
        fun beforeAction(state: String, action: Action<*>) { }
    }

    inner class InvalidBeforeActionMethods : BaseAnnotatedMiddleware<String>() {
        @BeforeAction("Invalid")
        fun beforeAction() { }
    }

    inner class InvalidAfterAction : BaseAnnotatedMiddleware<String>() {
        @AfterAction("")
        fun afterAction(state: String, action: Action<*>) { }
    }

    inner class InvalidAfterActionMethods : BaseAnnotatedMiddleware<String>() {
        @AfterAction("Invalid")
        fun afterAction() { }
    }

    inner class InvalidBeforeActionsMethods : BaseAnnotatedMiddleware<String>() {
        @BeforeActions
        fun beforeAction() { }
    }

    inner class InvalidAfterActionsMethods : BaseAnnotatedMiddleware<String>() {
        @AfterActions
        fun afterAction() { }
    }
}