package com.github.oxeanbits.redukt

import com.github.oxeanbits.redukt.handlers.AnnotatedHandlerRegistry
import kotlin.test.Test
import kotlin.test.assertEquals

class GeneratedHandlersTest {

    @Test
    fun annotatedClassesUseTheExpectedHandlers() {
        installGeneratedHandlers()

        val reducer = AnnotatedHandlerRegistry.reducerHandler(BaseAnnotatedReducerTest.ValidReducer::class)
        val middleware = AnnotatedHandlerRegistry.middlewareHandler(BaseAnnotatedMiddlewareTest.ValidMiddleware::class)

        assertEquals(usesGeneratedHandlers, reducer != null)
        assertEquals(usesGeneratedHandlers, middleware != null)
    }
}
