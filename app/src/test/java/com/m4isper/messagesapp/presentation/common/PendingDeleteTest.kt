package com.m4isper.messagesapp.presentation.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PendingDeleteTest {
    @Test
    fun `staged thread is deleted only after the undo window`() =
        runTest {
            val deleted = mutableListOf<Long>()
            var failures = 0
            val pending =
                PendingDelete(this, { id ->
                    deleted += id
                    true
                }, { failures++ })

            pending.stage(7L)
            runCurrent()
            assertEquals(DeleteWindow(threadIds = setOf(7L)), pending.window.value)

            advanceTimeBy(UNDO_TIMEOUT_MILLIS - 1)
            runCurrent()
            assertTrue(deleted.isEmpty())

            advanceTimeBy(2)
            runCurrent()
            assertEquals(listOf(7L), deleted)
            assertEquals(DeleteWindow(closing = true), pending.window.value)
            assertEquals(0, failures)
        }

    @Test
    fun `undo cancels the timer and restores the list`() =
        runTest {
            val deleted = mutableListOf<Long>()
            val pending =
                PendingDelete(this, { id ->
                    deleted += id
                    true
                }, {})
            pending.stage(7L)
            runCurrent()

            pending.undo()
            assertNull(pending.window.value)

            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()
            assertTrue(deleted.isEmpty())
        }

    @Test
    fun `second thread joins the same window and restarts the timer`() =
        runTest {
            val deleted = mutableListOf<Long>()
            val pending =
                PendingDelete(this, { id ->
                    deleted += id
                    true
                }, {})
            pending.stage(7L)
            runCurrent()
            advanceTimeBy(UNDO_TIMEOUT_MILLIS - 100)
            runCurrent()

            pending.stage(8L)
            runCurrent()
            assertEquals(setOf(7L, 8L), pending.window.value?.threadIds)

            advanceTimeBy(UNDO_TIMEOUT_MILLIS - 1)
            runCurrent()
            assertTrue(deleted.isEmpty())

            advanceTimeBy(2)
            runCurrent()
            assertEquals(setOf(7L, 8L), deleted.toSet())
        }

    @Test
    fun `failure is reported after commit`() =
        runTest {
            var failures = 0
            val pending = PendingDelete(this, { false }, { failures++ })
            pending.stage(7L)

            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            assertEquals(1, failures)
            assertEquals(DeleteWindow(closing = true), pending.window.value)
        }

    @Test
    fun `undo after commit is ignored`() =
        runTest {
            val deleted = mutableListOf<Long>()
            val pending =
                PendingDelete(this, { id ->
                    deleted += id
                    true
                }, {})
            pending.stage(7L)
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            pending.undo()

            assertEquals(DeleteWindow(closing = true), pending.window.value)
            assertEquals(listOf(7L), deleted)
        }

    @Test
    fun `window closed clears the closing state`() =
        runTest {
            val pending = PendingDelete(this, { true }, {})
            pending.stage(7L)
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            pending.windowClosed()

            assertNull(pending.window.value)
        }

    @Test
    fun `undo returns every restored thread id`() =
        runTest {
            val pending = PendingDelete(this, { true }, {})
            pending.stage(7L)
            pending.stage(8L)
            runCurrent()

            assertEquals(setOf(7L, 8L), pending.undo())
            assertNull(pending.window.value)
        }

    @Test
    fun `undo after commit restores nothing`() =
        runTest {
            val pending = PendingDelete(this, { true }, {})
            pending.stage(7L)
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            assertTrue(pending.undo().isEmpty())
        }

    @Test
    fun `stage is rejected while the window is committing`() =
        runTest {
            val deleted = mutableListOf<Long>()
            val pending =
                PendingDelete(this, { id ->
                    deleted += id
                    true
                }, {})
            pending.stage(7L)
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            assertEquals(false, pending.stage(8L))
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            assertEquals(DeleteWindow(closing = true), pending.window.value)
            assertEquals(listOf(7L), deleted)
        }

    @Test
    fun `clear cancels pending deletion when the screen goes away`() =
        runTest {
            val deleted = mutableListOf<Long>()
            val pending =
                PendingDelete(this, { id ->
                    deleted += id
                    true
                }, {})
            pending.stage(7L)
            runCurrent()

            pending.clear()

            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()
            assertNull(pending.window.value)
            assertTrue(deleted.isEmpty())
        }
}
