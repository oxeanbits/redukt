package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.middlewares.AfterAction
import com.github.oxeanbits.redukt.middlewares.AfterActions
import com.github.oxeanbits.redukt.middlewares.BaseAnnotatedMiddleware
import com.github.oxeanbits.redukt.middlewares.BeforeAction
import com.github.oxeanbits.redukt.middlewares.BeforeActions
import com.github.oxeanbits.redukt.reducers.Reducer
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BaseAnnotatedMiddlewareTest {
    private lateinit var redukt: Redukt<String>

    @BeforeTest
    fun setup() {
        installGeneratedHandlers()
        redukt = Redukt("initial")
    }

    @AfterTest
    fun close() {
        redukt.stop()
    }

    @Test
    fun whenUseBeforeAction() {
        var result: Pair<String, String>? = null
        val signal = Signal(1)

        val middleware = ValidMiddleware { state, actionName ->
            result = Pair(state, actionName)
            signal.countDown()
        }

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", result?.first)
        assertEquals("valid", result?.second)
    }

    @Test
    fun whenUseAfterAction() {
        var result: Pair<String, String>? = null
        val signal = Signal(1)

        val middleware = ValidMiddleware ( afterCallback = { state, actionName ->
            result = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", result?.first)
        assertEquals("valid", result?.second)
    }

    @Test
    fun whenUseBeforeAfterAction() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        val signal = Signal(2)

        val middleware = ValidMiddleware ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("valid", resultBefore?.second)
        assertEquals("initial", resultAfter?.first)
        assertEquals("valid", resultAfter?.second)
    }

    @Test
    fun whenChangeContent() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        val signal = Signal(2)

        val changerReducer = object: Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }

        val middleware = ValidMiddleware ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware
        redukt.reducers["changerReducer"] = changerReducer

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("valid", resultBefore?.second)
        assertEquals("new state", resultAfter?.first)
        assertEquals("valid", resultAfter?.second)
    }

    @Test
    fun whenUseBeforeActions() {
        var result: Pair<String, String>? = null
        val signal = Signal(1)

        val middleware = ValidMiddlewareActions { state, actionName ->
            result = Pair(state, actionName)
            signal.countDown()
        }

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", result?.first)
        assertEquals("valid", result?.second)
    }

    @Test
    fun whenUseAfterActions() {
        var result: Pair<String, String>? = null
        val signal = Signal(1)

        val middleware = ValidMiddlewareActions ( afterCallback = { state, actionName ->
            result = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", result?.first)
        assertEquals("valid", result?.second)
    }

    @Test
    fun whenUseBeforeAfterActions() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        val signal = Signal(2)

        val middleware = ValidMiddlewareActions ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("valid", resultBefore?.second)
        assertEquals("initial", resultAfter?.first)
        assertEquals("valid", resultAfter?.second)
    }

    @Test
    fun whenUseBeforeAfterActionsWithTwoFilters() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        var signal = Signal(2)

        val middleware = ValidMiddlewareActionsWithFilter ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("action_a", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("action_a", resultBefore?.second)
        assertEquals("initial", resultAfter?.first)
        assertEquals("action_a", resultAfter?.second)

        resultBefore = null
        resultAfter = null
        signal = Signal(2)

        redukt.dispatch(Action("action_b", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("action_b", resultBefore?.second)
        assertEquals("initial", resultAfter?.first)
        assertEquals("action_b", resultAfter?.second)
    }

    @Test
    fun whenUseBeforeAfterActionsWithTwoDifferentActions() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        var signal = Signal(2)

        val middleware = ValidMiddlewareActions ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("valid", resultBefore?.second)
        assertEquals("initial", resultAfter?.first)
        assertEquals("valid", resultAfter?.second)

        signal = Signal(2)

        redukt.dispatch(Action("otherAction", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("otherAction", resultBefore?.second)
        assertEquals("initial", resultAfter?.first)
        assertEquals("otherAction", resultAfter?.second)
    }

    @Test
    fun whenUseBeforeAfterActionsAndChangeContent() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        val signal = Signal(2)

        val reducer = object: Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }

        val middleware = ValidMiddlewareActions ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware
        redukt.reducers["reducer"] = reducer

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("valid", resultBefore?.second)
        assertEquals("new state", resultAfter?.first)
        assertEquals("valid", resultAfter?.second)
    }

    @Test
    fun whenUseBeforeAfterActionsAndChangeContentWithTwoFilters() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        var signal = Signal(2)

        val reducer = object: Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }

        val middleware = ValidMiddlewareActionsWithFilter ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware
        redukt.reducers["reducer"] = reducer

        redukt.dispatch(Action("action_a", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("action_a", resultBefore?.second)
        assertEquals("new state", resultAfter?.first)
        assertEquals("action_a", resultAfter?.second)

        resultBefore = null
        resultAfter = null
        signal = Signal(2)

        redukt.dispatch(Action("action_b", "new state second"), false)

        signal.await()

        assertEquals("new state", resultBefore?.first)
        assertEquals("action_b", resultBefore?.second)
        assertEquals("new state second", resultAfter?.first)
        assertEquals("action_b", resultAfter?.second)
    }

    @Test
    fun whenInterceptAllAnnotationsInOneClass() {
        var resultBefore: Pair<String, String>? = null
        var resultAfter: Pair<String, String>? = null
        var resultBefores: Pair<String, String>? = null
        var resultAfters: Pair<String, String>? = null
        val signal = Signal(2)

        val changerReducer = object: Reducer<String> {
            override fun reduce(state: String, action: Action<*>) = action.payload.toString()
        }

        val middleware = Middleware ({ state, actionName ->
            resultBefore = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfter = Pair(state, actionName)
            signal.countDown()
        },{ state, actionName ->
            resultBefores = Pair(state, actionName)
            signal.countDown()
        }, { state, actionName ->
            resultAfters = Pair(state, actionName)
            signal.countDown()
        })

        redukt.middlewares["middleware"] = middleware
        redukt.reducers["changerReducer"] = changerReducer

        redukt.dispatch(Action("valid", "new state"), false)

        signal.await()

        assertEquals("initial", resultBefore?.first)
        assertEquals("valid", resultBefore?.second)
        assertEquals("new state", resultAfter?.first)
        assertEquals("valid", resultAfter?.second)

        assertEquals("initial", resultBefores?.first)
        assertEquals("valid", resultBefores?.second)
        assertEquals("new state", resultAfters?.first)
        assertEquals("valid", resultAfters?.second)
    }

    inner class ValidMiddleware(val beforeCallback: ((String, String) -> Unit)? = null,
                                val afterCallback: ((String, String) -> Unit)? = null) :
            BaseAnnotatedMiddleware<String>() {

        @BeforeAction("valid")
        fun beforeAction(state: String, action: Action<*>) {
            beforeCallback?.invoke(state, action.name)
        }

        @AfterAction("valid")
        fun afterAction(state: String, action: Action<*>) {
            afterCallback?.invoke(state, action.name)
        }

    }

    inner class ValidMiddlewareActions(val beforeCallback: ((String, String) -> Unit)? = null,
                                       val afterCallback: ((String, String) -> Unit)? = null) :
            BaseAnnotatedMiddleware<String>() {

        @BeforeActions
        fun beforeActions(state: String, action: Action<*>) {
            beforeCallback?.invoke(state, action.name)
        }

        @AfterActions
        fun afterActions(state: String, action: Action<*>) {
            afterCallback?.invoke(state, action.name)
        }

    }

    inner class ValidMiddlewareActionsWithFilter(val beforeCallback: ((String, String) -> Unit)? = null,
                                       val afterCallback: ((String, String) -> Unit)? = null) :
            BaseAnnotatedMiddleware<String>() {

        @BeforeActions(["action_a", "action_b"])
        fun beforeActions(state: String, action: Action<*>) {
            beforeCallback?.invoke(state, action.name)
        }

        @AfterActions(["action_a", "action_b"])
        fun afterActions(state: String, action: Action<*>) {
            afterCallback?.invoke(state, action.name)
        }

    }

    inner class Middleware(val before: ((String, String) -> Unit)? = null,
                           val aftert: ((String, String) -> Unit)? = null,
                           val beforeActions: ((String, String) -> Unit)? = null,
                           val aftertActions: ((String, String) -> Unit)? = null) :
            BaseAnnotatedMiddleware<String>() {

        @BeforeAction("valid")
        fun beforeAction(state: String, action: Action<*>) {
            before?.invoke(state, action.name)
        }

        @AfterAction("valid")
        fun afterAction(state: String, action: Action<*>) {
            aftert?.invoke(state, action.name)
        }

        @BeforeActions
        fun beforeActions(state: String, action: Action<*>) {
            beforeActions?.invoke(state, action.name)
        }

        @AfterActions
        fun afterActions(state: String, action: Action<*>) {
            aftertActions?.invoke(state, action.name)
        }

    }
}