package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.telephony.SmsManager
import com.m4isper.messagesapp.data.retry.SharedPrefsAutoRetryStore
import com.m4isper.messagesapp.testing.EmptyMmsProvider
import com.m4isper.messagesapp.testing.FakeSmsProvider
import com.m4isper.messagesapp.testing.TestSmsManagerShadow
import com.m4isper.messagesapp.testing.receiveWithResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/**
 * Будильник автоповтора: упавшее SMS возвращается в outbox и переотправляется с
 * исходной SIM; пропавшее или уже отправленное сообщение только чистит счётчик.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [TestSmsManagerShadow::class])
class AutoRetryReceiverTest {
    private val application: Application = RuntimeEnvironment.getApplication()
    private val context get() = application
    private val provider = FakeSmsProvider()
    private val store = SharedPrefsAutoRetryStore(context)
    private val smsManager = requireNotNull(context.getSystemService(SmsManager::class.java))

    @Before
    fun setUp() {
        ShadowContentResolver.registerProviderInternal("sms", provider)
        ShadowContentResolver.registerProviderInternal("mms", EmptyMmsProvider())
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun failedRow(messageId: Long): ContentValues =
        ContentValues().apply {
            put("thread_id", THREAD_ID)
            put("address", ADDRESS)
            put("body", BODY)
            put("date", 1_000L)
            put("type", TYPE_FAILED)
            put("status", STATUS_FAILED)
            put("read", 1)
        }

    private fun retryIntent(
        messageId: Long,
        isMms: Boolean = false,
    ): Intent =
        Intent(context, AutoRetryReceiver::class.java).apply {
            action = AutoRetryReceiver.ACTION_AUTO_RETRY
            putExtra(AutoRetryReceiver.EXTRA_THREAD_ID, THREAD_ID)
            putExtra(AutoRetryReceiver.EXTRA_MESSAGE_ID, messageId)
            putExtra(AutoRetryReceiver.EXTRA_IS_MMS, isMms)
        }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("condition was not met in time", condition())
    }

    @Test
    fun `failed sms is moved back to outbox and sent again`() {
        val id = provider.seed(failedRow(messageId = 0L))
        store.recordAttempt("sms-$id")

        AutoRetryReceiver().receiveWithResult { onReceive(context, retryIntent(id)) }

        waitUntil {
            val movedToOutbox =
                provider.updates.any { (rowId, values) ->
                    rowId == id && values.getAsInteger("type") == TYPE_OUTBOX
                }
            // Обновление строки в провайдере происходит до вызова SmsManager, поэтому
            // ждём и сам факт передачи текста в SmsManager, иначе на медленном CI гонка.
            movedToOutbox && shadowOf(smsManager).lastSentTextMessageParams?.text == BODY
        }
        val sent = requireNotNull(shadowOf(smsManager).lastSentTextMessageParams)
        assertEquals(BODY, sent.text)
        assertEquals(ADDRESS, sent.destinationAddress)
    }

    @Test
    fun `missing message clears attempts and cancels the alarm`() {
        store.recordAttempt("sms-77")

        AutoRetryReceiver().receiveWithResult { onReceive(context, retryIntent(77L)) }

        waitUntil { store.attempts("sms-77") == 0 }
        assertEquals(0, store.attempts("sms-77"))
        assertTrue(provider.updates.isEmpty())
    }

    @Test
    fun `already sent message is not retried and its counter is cleared`() {
        val row =
            failedRow(messageId = 0L).apply {
                put("type", TYPE_SENT)
                put("status", STATUS_NONE)
            }
        val id = provider.seed(row)
        store.recordAttempt("sms-$id")

        AutoRetryReceiver().receiveWithResult { onReceive(context, retryIntent(id)) }

        waitUntil { store.attempts("sms-$id") == 0 }
        assertTrue(provider.updates.isEmpty())
        assertEquals(0, store.attempts("sms-$id"))
    }

    private companion object {
        const val THREAD_ID = 7L
        const val ADDRESS = "+79990001122"
        const val BODY = "Повтор после сбоя"
        const val TYPE_FAILED = 5
        const val TYPE_OUTBOX = 4
        const val TYPE_SENT = 2
        const val STATUS_FAILED = 64
        const val STATUS_NONE = -1
    }
}
