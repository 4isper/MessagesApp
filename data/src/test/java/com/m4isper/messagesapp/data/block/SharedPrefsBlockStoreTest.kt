package com.m4isper.messagesapp.data.block

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsBlockStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `blocked numbers survive a new store instance`() =
        runBlocking {
            SharedPrefsBlockStore(context).block("+79990001122")
            assertEquals(setOf("+79990001122"), SharedPrefsBlockStore(context).observeBlockedAddresses().first())
        }

    @Test
    fun `same number in another formatting is not added twice`() =
        runBlocking {
            val store = SharedPrefsBlockStore(context)
            store.block("+79990001122")
            store.block("8 (999) 000-11-22")
            assertEquals(1, store.observeBlockedAddresses().first().size)
        }

    @Test
    fun `unblock removes the number in any formatting`() =
        runBlocking {
            val store = SharedPrefsBlockStore(context)
            store.block("+79990001122")
            store.unblock("8 999 000-11-22")
            assertFalse(store.isBlocked("+79990001122"))
            assertTrue(store.observeBlockedAddresses().first().isEmpty())
        }

    @Test
    fun `blank address is ignored`() =
        runBlocking {
            val store = SharedPrefsBlockStore(context)
            store.block("   ")
            assertTrue(store.observeBlockedAddresses().first().isEmpty())
        }
}
