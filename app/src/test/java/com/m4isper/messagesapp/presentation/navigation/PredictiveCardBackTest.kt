package com.m4isper.messagesapp.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictiveCardBackTest {
    private fun scene(key: String): Scene<Any> =
        object : Scene<Any> {
            override val key: Any = key
            override val entries: List<NavEntry<Any>> = emptyList()
            override val previousEntries: List<NavEntry<Any>> = emptyList()
            override val content: @Composable () -> Unit = {}
        }

    @Test
    fun `progress follows back gesture easing and clamps`() {
        val state = PredictiveCardState()
        val outgoing = scene("chat")
        val incoming = scene("list")

        state.start(outgoing, incoming, fromLeftEdge = true)

        assertTrue(state.isActive)
        assertEquals(0.90f, state.pivotX)
        assertEquals(0f, state.visual)

        state.onProgress(0.5f)
        assertEquals(0.5f, state.rawProgress)
        assertEquals(0.89f, state.visual, 0.02f)

        state.onProgress(2f)
        assertEquals(1f, state.rawProgress)
        assertEquals(1f, state.visual, 0.001f)

        state.onProgress(-1f)
        assertEquals(0f, state.rawProgress)
        assertEquals(0f, state.visual, 0.001f)
    }

    @Test
    fun `right edge swipe mirrors pivot and second start is ignored`() {
        val state = PredictiveCardState()
        state.start(scene("first"), scene("prev"), fromLeftEdge = false)
        assertEquals(0.10f, state.pivotX)

        state.onProgress(0.4f)
        state.start(scene("other"), null, fromLeftEdge = true)

        assertEquals(0.10f, state.pivotX)
        assertEquals(0.4f, state.rawProgress)
    }

    @Test
    fun `release is recorded once and reset clears card`() {
        val state = PredictiveCardState()
        state.start(scene("chat"), scene("list"), fromLeftEdge = true)
        state.onProgress(0.3f)

        state.requestRelease(CardRelease.CANCEL)
        assertEquals(CardRelease.CANCEL, state.release)
        state.requestRelease(CardRelease.COMMIT)
        assertEquals(CardRelease.CANCEL, state.release)

        state.updateDismiss(0.6f)
        assertEquals(0.6f, state.dismiss)
        state.updateVisual(0.2f)
        assertEquals(0.2f, state.visual)

        state.reset()
        assertFalse(state.isActive)
        assertNull(state.release)
        assertEquals(0f, state.visual)
        assertEquals(0f, state.dismiss)
        assertEquals(0f, state.rawProgress)
    }

    @Test
    fun `commit slide lasts fixed 150ms unless display runs out of time`() {
        assertEquals(150, cardCommitDurationMillis(0.25f))
        assertEquals(150, cardCommitDurationMillis(0.5f))
        assertEquals(150, cardCommitDurationMillis(0.75f))
        assertEquals(120, cardCommitDurationMillis(0.8f))
        assertEquals(1, cardCommitDurationMillis(1f))
    }

    @Test
    fun `idle fallback cancels active gesture without release`() {
        val state = PredictiveCardState()
        state.start(scene("chat"), scene("list"), fromLeftEdge = true)
        state.releaseOnIdleIfNeeded()
        assertEquals(CardRelease.CANCEL, state.release)

        val fresh = PredictiveCardState()
        fresh.releaseOnIdleIfNeeded()
        assertNull(fresh.release)
    }
}
