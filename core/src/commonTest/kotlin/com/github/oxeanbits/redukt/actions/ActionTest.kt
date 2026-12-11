package com.github.oxeanbits.redukt.actions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ActionTest {

    @Test
    fun whenCreateActionWithoutPayload() {
        val action = Action<Any?>("TEST")

        assertNull(action.payload)
        assertEquals("TEST", action.name)
    }

    @Test
    fun whenCreateActionWithStringPayload() {
        val action = Action("TEST", "payload")

        assertEquals("payload", action.payload)
        assertEquals("TEST", action.name)
    }
}
