package com.m4isper.messagesapp.data.starred

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsStarredStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `starred keys survive a new store instance`() =
        runBlocking {
            SharedPrefsStarredStore(context).setStarred("sms-7", starred = true)
            SharedPrefsStarredStore(context).setStarred("mms-3", starred = true)

            assertEquals(
                setOf("sms-7", "mms-3"),
                SharedPrefsStarredStore(context).observeStarredKeys().first(),
            )
        }

    @Test
    fun `unstarring removes only the requested key`() =
        runBlocking {
            val store = SharedPrefsStarredStore(context)
            store.setStarred("sms-1", starred = true)
            store.setStarred("sms-2", starred = true)
            store.setStarred("sms-1", starred = false)

            assertEquals(setOf("sms-2"), store.observeStarredKeys().first())
        }

    @Test
    fun `blank keys are ignored and unstarring an unknown key keeps state intact`() =
        runBlocking {
            val store = SharedPrefsStarredStore(context)
            store.setStarred("   ", starred = true)
            store.setStarred("sms-3", starred = false)

            assertTrue(store.observeStarredKeys().first().isEmpty())
        }
}
