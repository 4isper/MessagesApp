package com.m4isper.messagesapp.data.sms

import com.m4isper.messagesapp.domain.model.DeliveryState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SharedPrefsDeliveryStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `delivery report survives a new store instance`() =
        runBlocking {
            SharedPrefsDeliveryStore(context).record(5L, DeliveryState.DELIVERED)
            assertEquals(
                mapOf(5L to DeliveryState.DELIVERED),
                SharedPrefsDeliveryStore(context).states.first(),
            )
        }

    @Test
    fun `failed delivery of one part is not overridden by success of another`() =
        runBlocking {
            val store = SharedPrefsDeliveryStore(context)
            store.record(5L, DeliveryState.FAILED)
            store.record(5L, DeliveryState.DELIVERED)
            assertEquals(DeliveryState.FAILED, store.states.first()[5L])
        }

    @Test
    fun `clear removes only the requested message`() =
        runBlocking {
            val store = SharedPrefsDeliveryStore(context)
            store.record(1L, DeliveryState.DELIVERED)
            store.record(2L, DeliveryState.FAILED)
            store.clear(1L)
            assertEquals(mapOf(2L to DeliveryState.FAILED), store.states.first())
        }

    @Test
    fun `report written by receiver is read by a new store`() =
        runBlocking {
            writeDeliveryReport(context, 9L, DeliveryState.DELIVERED)
            assertEquals(
                mapOf(9L to DeliveryState.DELIVERED),
                SharedPrefsDeliveryStore(context).states.first(),
            )
        }

    @Test
    fun `clear allows a fresh report after resend`() =
        runBlocking {
            val store = SharedPrefsDeliveryStore(context)
            store.record(7L, DeliveryState.FAILED)
            store.clear(7L)
            store.record(7L, DeliveryState.DELIVERED)
            assertEquals(DeliveryState.DELIVERED, store.states.first()[7L])
            assertTrue(SharedPrefsDeliveryStore(context).states.first()[7L] == DeliveryState.DELIVERED)
        }
}
