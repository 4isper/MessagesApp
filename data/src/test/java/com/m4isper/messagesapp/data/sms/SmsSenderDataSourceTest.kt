package com.m4isper.messagesapp.data.sms

import android.content.Context
import android.net.Uri
import android.telephony.SmsManager
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.TestSmsManagerShadow
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [TestSmsManagerShadow::class])
class SmsSenderDataSourceTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val deliveryStore = SharedPrefsDeliveryStore(context)
    private val sender =
        SmsSenderDataSource(
            context = context,
            writer = SmsWriterDataSource(context),
            deliveryStore = deliveryStore,
        )
    private val smsManager = requireNotNull(context.getSystemService(SmsManager::class.java))

    @Before
    fun setUpProvider() {
        provider.onInsert = { _, _ -> Uri.parse("content://sms/42") }
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms/42") cursorOf(mapOf(SmsColumns.THREAD_ID to 7L)) else null
        }
    }

    @Test
    fun `send rejects when the app is not the default sms app`() =
        runBlocking {
            provider.onInsert = { _, _ -> throw SecurityException("not default") }

            val result = sender.send(threadId = null, address = ADDRESS, body = "Привет", subscriptionId = null)

            assertEquals(SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP), result)
            assertNull(shadowOf(smsManager).lastSentTextMessageParams)
        }

    @Test
    fun `send rejects when provider returns no outbox row`() =
        runBlocking {
            provider.onInsert = { _, _ -> null }

            val result = sender.send(threadId = null, address = ADDRESS, body = "Привет", subscriptionId = null)

            assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
            assertNull(shadowOf(smsManager).lastSentTextMessageParams)
        }

    @Test
    fun `send queues message and clears old delivery report`() =
        runBlocking {
            deliveryStore.record(42L, DeliveryState.FAILED)

            val result = sender.send(threadId = 7L, address = ADDRESS, body = "Привет", subscriptionId = null)

            assertEquals(SendMessageResult.Queued(threadId = 7L), result)
            val values = requireNotNull(provider.inserts.single().values)
            assertEquals(SmsColumns.TYPE_OUTBOX, values.getAsInteger(SmsColumns.TYPE))
            assertEquals(7L, values.getAsLong(SmsColumns.THREAD_ID))
            val sent = shadowOf(smsManager).lastSentTextMessageParams
            assertEquals(ADDRESS, sent.destinationAddress)
            assertEquals("Привет", sent.text)
            assertNotNull(sent.sentIntent)
            assertNotNull(sent.deliveryIntent)
            assertTrue(deliveryStore.states.first().isEmpty())
        }

    @Test
    fun `long message is sent as multipart with per-part intents`() =
        runBlocking {
            val body = "а".repeat(250)

            val result = sender.send(threadId = null, address = ADDRESS, body = body, subscriptionId = null)

            assertEquals(SendMessageResult.Queued(threadId = 7L), result)
            val sent = requireNotNull(shadowOf(smsManager).lastSentMultipartTextMessageParams)
            assertTrue(sent.parts.size > 1)
            assertEquals(sent.parts.size, sent.sentIntents.size)
            assertEquals(sent.parts.size, sent.deliveryIntents.size)
            assertEquals(body, sent.parts.joinToString(separator = ""))
            assertEquals(ADDRESS, sent.destinationAddress)
        }

    @Test
    fun `resend resets the failed row and sends it again`() =
        runBlocking {
            provider.onUpdate = { 1 }

            val result = sender.resend(failedMessage(id = 42L), subscriptionId = null)

            assertEquals(SendMessageResult.Queued(threadId = 7L), result)
            val reset = provider.updates.single()
            assertEquals("content://sms/42", reset.uri.toString())
            assertEquals(SmsColumns.TYPE_OUTBOX, reset.values?.getAsInteger(SmsColumns.TYPE))
            assertEquals("Повтор", shadowOf(smsManager).lastSentTextMessageParams.text)
            assertTrue(provider.inserts.isEmpty())
        }

    @Test
    fun `resend restores failed row instead of deleting it when sms manager rejects synchronously`() =
        runBlocking {
            provider.onUpdate = { 1 }
            TestSmsManagerShadow.sendFailure = IllegalArgumentException("bad destination")
            try {
                val result = sender.resend(failedMessage(id = 42L), subscriptionId = null)

                assertEquals(SendMessageResult.Rejected(SendFailureReason.FAILED), result)
                val reset = provider.updates.first()
                assertEquals(SmsColumns.TYPE_OUTBOX, reset.values?.getAsInteger(SmsColumns.TYPE))
                val restored = provider.updates.last()
                assertEquals("content://sms/42", restored.uri.toString())
                assertEquals(SmsColumns.TYPE_FAILED, restored.values?.getAsInteger(SmsColumns.TYPE))
                assertEquals(SmsColumns.STATUS_FAILED, restored.values?.getAsInteger(SmsColumns.STATUS))
                assertTrue(provider.deletes.isEmpty())
            } finally {
                TestSmsManagerShadow.sendFailure = null
            }
        }

    @Test
    fun `resend rejects when the failed row is missing or forbidden`() =
        runBlocking {
            val failed = failedMessage(id = 42L)
            provider.onUpdate = { 0 }

            assertEquals(
                SendMessageResult.Rejected(SendFailureReason.FAILED),
                sender.resend(failed, subscriptionId = null),
            )

            provider.onUpdate = { throw SecurityException("denied") }
            assertEquals(
                SendMessageResult.Rejected(SendFailureReason.NOT_DEFAULT_SMS_APP),
                sender.resend(failed, subscriptionId = null),
            )
            assertNull(shadowOf(smsManager).lastSentTextMessageParams)
        }

    private fun failedMessage(id: Long): Message =
        Message(
            id = id,
            threadId = 7L,
            address = ADDRESS,
            body = "Повтор",
            timestampMillis = 100L,
            direction = MessageDirection.OUTGOING,
            status = MessageStatus.FAILED,
            isRead = true,
        )

    private companion object {
        const val ADDRESS = "+79990001122"
    }
}
