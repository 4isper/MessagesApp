package com.m4isper.messagesapp.data.archive

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsArchiveStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `archive survives a new store instance`() =
        runBlocking {
            SharedPrefsArchiveStore(context).setArchived(threadId = 7L, archived = true)
            assertEquals(setOf(7L), SharedPrefsArchiveStore(context).observeArchivedThreadIds().first())
        }

    @Test
    fun `unarchive removes only the requested thread`() =
        runBlocking {
            val store = SharedPrefsArchiveStore(context)
            store.setArchived(threadId = 1L, archived = true)
            store.setArchived(threadId = 2L, archived = true)
            store.setArchived(threadId = 1L, archived = false)
            assertEquals(setOf(2L), store.observeArchivedThreadIds().first())
        }

    @Test
    fun `unarchiving a thread that is not archived keeps state intact`() =
        runBlocking {
            val store = SharedPrefsArchiveStore(context)
            store.setArchived(threadId = 3L, archived = false)
            assertTrue(store.observeArchivedThreadIds().first().isEmpty())
        }
}
