package com.m4isper.messagesapp.data.sim

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsSimChoiceStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `choice survives a new store instance`() =
        runBlocking {
            SharedPrefsSimChoiceStore(context).setChosenSim("thread:1", 2)
            assertEquals(2, SharedPrefsSimChoiceStore(context).chosenSim("thread:1"))
        }

    @Test
    fun `missing choice means default sim`() =
        runBlocking {
            assertNull(SharedPrefsSimChoiceStore(context).chosenSim("thread:404"))
        }

    @Test
    fun `null clears the choice`() =
        runBlocking {
            val store = SharedPrefsSimChoiceStore(context)
            store.setChosenSim("thread:1", 2)
            store.setChosenSim("thread:1", null)
            assertNull(store.chosenSim("thread:1"))
        }

    @Test
    fun `choice is stored per conversation key`() =
        runBlocking {
            val store = SharedPrefsSimChoiceStore(context)
            store.setChosenSim("thread:1", 1)
            store.setChosenSim("thread:2", 2)
            assertEquals(1, store.chosenSim("thread:1"))
            assertEquals(2, store.chosenSim("thread:2"))
        }

    @Test
    fun `prune removes choices of missing threads but keeps address keys`() =
        runBlocking {
            val store = SharedPrefsSimChoiceStore(context)
            store.setChosenSim("thread:1", 1)
            store.setChosenSim("thread:2", 2)
            store.setChosenSim("address:+79990001122", 1)

            store.prune(setOf(2L))

            assertNull(store.chosenSim("thread:1"))
            assertEquals(2, store.chosenSim("thread:2"))
            assertEquals(1, SharedPrefsSimChoiceStore(context).chosenSim("address:+79990001122"))
        }
}
