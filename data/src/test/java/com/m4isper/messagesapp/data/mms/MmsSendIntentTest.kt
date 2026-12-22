package com.m4isper.messagesapp.data.mms

import android.content.Intent
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MmsSendIntentTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `send request round trips through intent extras`() {
        val request =
            MmsSendRequest(
                requestId = "req-1",
                filePath = "/files/mms/outgoing_req-1.pdu",
                mmsRowId = 501L,
                threadId = 42L,
                address = "+79990001122",
                subscriptionId = 5,
                attempts = 2,
            )
        val intent = Intent(context, MmsSendIntentTest::class.java).apply { request.putInto(this) }

        assertEquals(request, intent.readMmsSendRequest())
    }

    @Test
    fun `missing or broken extras yield null`() {
        assertNull(Intent().readMmsSendRequest())
        val partial =
            Intent()
                .putExtra("com.m4isper.messagesapp.extra.MMS_SEND_REQUEST_ID", "req-1")
                .putExtra("com.m4isper.messagesapp.extra.MMS_SEND_FILE", "/tmp/x.pdu")
        assertNull(partial.readMmsSendRequest())
    }

    @Test
    fun `absent subscription stays null`() {
        val request =
            MmsSendRequest(
                requestId = "req-2",
                filePath = "/tmp/x.pdu",
                mmsRowId = 1L,
                threadId = 2L,
                address = "+79990001122",
                subscriptionId = null,
                attempts = 1,
            )
        val intent = Intent().apply { request.putInto(this) }

        assertNull(intent.readMmsSendRequest()?.subscriptionId)
    }
}
