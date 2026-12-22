package com.m4isper.messagesapp.data.mms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MmsRequestStoreTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `pending request survives a new store instance`() {
        val request =
            PendingMmsRequest(
                id = "req-1",
                locationUrl = "http://mmsc.example/mms/1",
                transactionId = "54584e2d31",
                from = "+79990001122",
                subject = "Тема",
                expiresAtMillis = 1_800_000_000_000L,
                subscriptionId = 5,
                filePath = "/tmp/incoming_req-1.pdu",
                attempts = 2,
            )

        SharedPrefsMmsRequestStore(context).put(request)

        assertEquals(request, SharedPrefsMmsRequestStore(context).get("req-1"))
    }

    @Test
    fun `missing optional fields decode as null and remove clears the request`() {
        val store = SharedPrefsMmsRequestStore(context)
        val request =
            PendingMmsRequest(
                id = "req-2",
                locationUrl = "http://mmsc.example/mms/2",
                transactionId = "",
                from = "",
                subject = "",
                expiresAtMillis = null,
                subscriptionId = null,
                filePath = "/tmp/incoming_req-2.pdu",
                attempts = 1,
            )
        store.put(request)

        val restored = requireNotNull(store.get("req-2"))
        assertNull(restored.expiresAtMillis)
        assertNull(restored.subscriptionId)
        assertEquals(1, restored.attempts)

        store.remove("req-2")
        assertNull(store.get("req-2"))
    }
}
