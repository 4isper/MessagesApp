package com.m4isper.messagesapp.data.sms

import android.app.Activity
import android.content.Intent
import com.m4isper.messagesapp.data.testing.receiveWithResult
import com.m4isper.messagesapp.domain.model.DeliveryState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SmsDeliveredReceiverTest {
    private val context = RuntimeEnvironment.getApplication()
    private val receiver = SmsDeliveredReceiver()

    private fun deliverResult(
        messageId: String?,
        resultCode: Int,
    ) {
        val intent =
            Intent(SmsDeliveredReceiver.ACTION_SMS_DELIVERED).apply {
                if (messageId != null) putExtra(SmsDeliveredReceiver.EXTRA_MESSAGE_ID, messageId)
            }
        receiver.receiveWithResult(resultCode) { onReceive(context, intent) }
    }

    @Test
    fun `successful delivery is stored`() =
        runBlocking {
            deliverResult("17", Activity.RESULT_OK)

            assertEquals(mapOf(17L to DeliveryState.DELIVERED), SharedPrefsDeliveryStore(context).states.first())
        }

    @Test
    fun `failed delivery is stored`() =
        runBlocking {
            deliverResult("17", Activity.RESULT_OK)
            deliverResult("17", Activity.RESULT_CANCELED)

            assertEquals(mapOf(17L to DeliveryState.FAILED), SharedPrefsDeliveryStore(context).states.first())
        }

    @Test
    fun `missing or invalid message id is ignored`() =
        runBlocking {
            deliverResult(null, Activity.RESULT_OK)
            deliverResult("abc", Activity.RESULT_OK)
            deliverResult("", Activity.RESULT_OK)

            assertEquals(emptyMap<Long, DeliveryState>(), SharedPrefsDeliveryStore(context).states.first())
        }
}
