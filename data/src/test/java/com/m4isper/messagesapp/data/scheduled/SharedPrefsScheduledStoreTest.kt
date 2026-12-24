package com.m4isper.messagesapp.data.scheduled

import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsScheduledStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `scheduled messages survive a new store instance sorted by send time`() =
        runBlocking {
            val store = SharedPrefsScheduledStore(context)
            store.add(ScheduledMessage("late", "+79990001122", "Позже", sendAtMillis = 2_000L))
            store.add(
                ScheduledMessage(
                    id = "early",
                    address = "+79990003344",
                    body = "Раньше",
                    sendAtMillis = 1_000L,
                    subscriptionId = 2,
                    threadId = 7L,
                    repeat = RepeatRule.YEARLY,
                ),
            )

            val restored = SharedPrefsScheduledStore(context).observeScheduledMessages().first()

            assertEquals(listOf("early", "late"), restored.map { it.id })
            assertEquals(2, restored.first().subscriptionId)
            assertEquals(7L, restored.first().threadId)
            assertEquals(1_000L, restored.first().sendAtMillis)
            assertEquals(RepeatRule.YEARLY, restored.first().repeat)
            assertEquals(RepeatRule.NONE, restored.last().repeat)
        }

    @Test
    fun `remove deletes only the requested scheduled message`() =
        runBlocking {
            val store = SharedPrefsScheduledStore(context)
            store.add(ScheduledMessage("a", "+79990001122", "Первое", 1_000L))
            store.add(ScheduledMessage("b", "+79990001122", "Второе", 2_000L))
            store.remove("a")
            val restored = SharedPrefsScheduledStore(context).observeScheduledMessages().first()
            assertEquals(listOf("b"), restored.map { it.id })
        }
}
