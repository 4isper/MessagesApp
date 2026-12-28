package com.m4isper.messagesapp.presentation.conversations.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HeaderCollapseStateTest {
    @Test
    fun `scroll down closes the header and scroll up opens it back`() {
        val state = HeaderCollapseState()
        state.onMeasured(200)

        state.consume(-120f)
        assertEquals(120f, state.offsetPx, DELTA)

        state.consume(-500f)
        assertEquals(200f, state.offsetPx, DELTA)

        state.consume(80f)
        assertEquals(120f, state.offsetPx, DELTA)

        state.expand()
        assertEquals(0f, state.offsetPx, DELTA)
    }

    @Test
    fun `delta is consumed only when it changes the offset`() {
        val state = HeaderCollapseState()
        state.onMeasured(100)

        assertTrue(state.canConsume(-10f))
        assertFalse(state.canConsume(10f))

        state.consume(-100f)
        assertFalse(state.canConsume(-10f))
        assertTrue(state.canConsume(10f))
    }

    @Test
    fun `zero height does not consume scroll`() {
        val state = HeaderCollapseState()

        assertFalse(state.canConsume(-10f))
    }

    @Test
    fun `measurement clamps the offset to the new height`() {
        val state = HeaderCollapseState()
        state.onMeasured(200)
        state.consume(-150f)

        state.onMeasured(100)

        assertEquals(100f, state.offsetPx, DELTA)
    }

    private companion object {
        const val DELTA = 0.01f
    }
}
