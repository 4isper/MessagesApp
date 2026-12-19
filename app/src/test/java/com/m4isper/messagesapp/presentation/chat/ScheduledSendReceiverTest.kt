package com.m4isper.messagesapp.presentation.chat

import android.app.AlarmManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import com.m4isper.messagesapp.data.scheduled.SharedPrefsScheduledStore
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.testing.receiveWithResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScheduledSendReceiverTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider = RejectingSmsProvider()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    @Test
    fun `rejected scheduled send keeps the record and schedules a retry alarm`() =
        runBlocking {
            val sendAt = System.currentTimeMillis() + 60_000L
            val message =
                ScheduledMessage(
                    id = "scheduled-reject",
                    address = "+79990001122",
                    body = "Повторить позже",
                    sendAtMillis = sendAt,
                    threadId = 7L,
                )
            ShadowContentResolver.registerProviderInternal("sms", provider)
            SharedPrefsScheduledStore(context).add(message)
            val before = System.currentTimeMillis()

            ScheduledSendReceiver().receiveWithResult {
                onReceive(
                    context,
                    Intent(context, ScheduledSendReceiver::class.java).apply {
                        action = ScheduledSendReceiver.ACTION_SEND_SCHEDULED
                        putExtra(ScheduledSendReceiver.EXTRA_ID, message.id)
                        putExtra(ScheduledSendReceiver.EXTRA_ADDRESS, message.address)
                        putExtra(ScheduledSendReceiver.EXTRA_BODY, message.body)
                        putExtra(ScheduledSendReceiver.EXTRA_SEND_AT, message.sendAtMillis)
                        putExtra(ScheduledSendReceiver.EXTRA_THREAD_ID, 7L)
                    },
                )
            }
            // PendingResult завершается в finally после записи решения, дожидаемся результата в хранилище.
            waitUntil { scheduledAlarms().isNotEmpty() }

            val alarms = scheduledAlarms()
            assertTrue(alarms.single().triggerAtTime >= before + ScheduledSendAlarmScheduler.RETRY_DELAY_MS)
            val stored = SharedPrefsScheduledStore(context).observeScheduledMessages().first()
            assertTrue(stored.any { it.id == message.id })
        }

    private fun scheduledAlarms(): List<ShadowAlarmManager.ScheduledAlarm> = shadowOf(alarmManager).scheduledAlarms

    private class RejectingSmsProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("condition was not met in time", condition())
    }
}
