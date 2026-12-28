package com.m4isper.messagesapp.data.settings

import com.m4isper.messagesapp.domain.model.AutoReply
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsAutoReplyHistoryTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `records replies per address counts within the day and survives a new instance`() =
        runTest {
            val history = SharedPrefsAutoReplyHistory(context)
            val now = System.currentTimeMillis()
            history.record("+79990001122", now - 1_000L)
            history.record("+79990001122", now)

            val restored = SharedPrefsAutoReplyHistory(context)
            assertEquals(now, restored.lastReplyAt("+7 999 000-11-22"))
            assertEquals(2, restored.countSince(now - AutoReply.MILLIS_PER_DAY))
            assertEquals(1, restored.countSince(now - 100L))
            assertEquals(0L, restored.lastReplyAt("+79990003344"))
        }

    @Test
    fun `entries older than a day are ignored`() =
        runTest {
            val history = SharedPrefsAutoReplyHistory(context)
            val now = System.currentTimeMillis()
            history.record("+79990001122", now - AutoReply.MILLIS_PER_DAY - 10_000L)

            assertEquals(0L, history.lastReplyAt("+79990001122"))
            assertEquals(0, history.countSince(0L))
        }
}
