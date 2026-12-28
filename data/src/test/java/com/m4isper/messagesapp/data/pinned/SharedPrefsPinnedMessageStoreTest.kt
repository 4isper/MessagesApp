package com.m4isper.messagesapp.data.pinned

import com.m4isper.messagesapp.domain.repository.PinnedMessageStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsPinnedMessageStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `pinned keys survive a new store instance newest first`() =
        runBlocking {
            val store = SharedPrefsPinnedMessageStore(context)
            store.setPinned("sms-7", pinned = true)
            store.setPinned("mms-3", pinned = true)

            assertEquals(
                listOf("mms-3", "sms-7"),
                SharedPrefsPinnedMessageStore(context).observePinnedKeys().first(),
            )
        }

    @Test
    fun `unpinning removes only the requested key`() =
        runBlocking {
            val store = SharedPrefsPinnedMessageStore(context)
            store.setPinned("sms-1", pinned = true)
            store.setPinned("sms-2", pinned = true)
            store.setPinned("sms-1", pinned = false)

            assertEquals(listOf("sms-2"), store.observePinnedKeys().first())
        }

    @Test
    fun `pinning the same message again moves it to the front without duplicates`() =
        runBlocking {
            val store = SharedPrefsPinnedMessageStore(context)
            store.setPinned("sms-1", pinned = true)
            store.setPinned("sms-2", pinned = true)
            store.setPinned("sms-1", pinned = true)

            assertEquals(listOf("sms-1", "sms-2"), store.observePinnedKeys().first())
        }

    @Test
    fun `blank keys are ignored and only the newest pins are kept`() =
        runBlocking {
            val store = SharedPrefsPinnedMessageStore(context)
            store.setPinned("   ", pinned = true)
            store.setPinned("sms-3", pinned = false)
            assertTrue(store.observePinnedKeys().first().isEmpty())

            repeat(PinnedMessageStore.MAX_COUNT + 2) { index ->
                store.setPinned("sms-${index + 1}", pinned = true)
            }
            val keys = store.observePinnedKeys().first()
            assertEquals(PinnedMessageStore.MAX_COUNT, keys.size)
            assertEquals("sms-${PinnedMessageStore.MAX_COUNT + 2}", keys.first())
            assertTrue("sms-1" !in keys)
        }
}
