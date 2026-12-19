package com.m4isper.messagesapp.data.sms

import android.app.Activity
import android.content.Intent
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.receiveWithResult
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SmsSentReceiverTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val receiver = SmsSentReceiver()

    private fun intent(messageUri: String? = "content://sms/42"): Intent =
        Intent(SmsSentReceiver.ACTION_SMS_SENT).apply {
            if (messageUri != null) putExtra(SmsSentReceiver.EXTRA_MESSAGE_URI, messageUri)
        }

    @Test
    fun `successful send marks the message sent`() {
        provider.onUpdate = { 1 }

        receiver.receiveWithResult(Activity.RESULT_OK) { onReceive(context, intent()) }

        val update = provider.updates.single()
        assertEquals("content://sms/42", update.uri.toString())
        assertEquals(SmsColumns.TYPE_SENT, update.values?.getAsInteger(SmsColumns.TYPE))
        assertEquals(SmsColumns.STATUS_NONE, update.values?.getAsInteger(SmsColumns.STATUS))
    }

    @Test
    fun `failed send marks the message failed`() {
        provider.onUpdate = { 1 }

        receiver.receiveWithResult(Activity.RESULT_CANCELED) { onReceive(context, intent("content://sms/43")) }

        val update = provider.updates.single()
        assertEquals("content://sms/43", update.uri.toString())
        assertEquals(SmsColumns.TYPE_FAILED, update.values?.getAsInteger(SmsColumns.TYPE))
        assertEquals(SmsColumns.STATUS_FAILED, update.values?.getAsInteger(SmsColumns.STATUS))
    }

    @Test
    fun `missing message uri is ignored`() {
        receiver.onReceive(context, intent(messageUri = null))

        assertTrue(provider.updates.isEmpty())
    }

    @Test
    fun `forbidden update does not crash the receiver`() {
        provider.onUpdate = { throw SecurityException("denied") }

        receiver.receiveWithResult(Activity.RESULT_OK) { onReceive(context, intent()) }

        assertTrue(provider.updates.isEmpty())
    }
}
