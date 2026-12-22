package com.m4isper.messagesapp.data.mms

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
class SharedPrefsMmsReportStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `report upgrades delivered to read and persists across instances`() =
        runBlocking {
            val store = SharedPrefsMmsReportStore(context)
            store.record(5L, DeliveryState.DELIVERED)
            store.record(5L, DeliveryState.READ)

            assertEquals(mapOf(5L to DeliveryState.READ), store.states.first())

            val other = SharedPrefsMmsReportStore(context)
            assertEquals(mapOf(5L to DeliveryState.READ), other.states.first())
            other.record(5L, DeliveryState.DELIVERED)
            assertEquals(DeliveryState.READ, store.states.first()[5L])
        }

    @Test
    fun `clear removes the report from memory and preferences`() =
        runBlocking {
            val store = SharedPrefsMmsReportStore(context)
            store.record(6L, DeliveryState.DELIVERED)

            store.clear(6L)

            assertTrue(store.states.first().isEmpty())
            assertTrue(SharedPrefsMmsReportStore(context).states.first().isEmpty())
        }
}
