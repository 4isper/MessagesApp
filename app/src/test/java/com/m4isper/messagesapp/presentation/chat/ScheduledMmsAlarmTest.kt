package com.m4isper.messagesapp.presentation.chat

import android.app.AlarmManager
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.testing.operationIntent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScheduledMmsAlarmTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val scheduler = ScheduledSendAlarmScheduler(context)

    @Test
    fun `alarm for scheduled mms carries subject and attachment metadata`() {
        val attachment = ScheduledAttachment("image/jpeg", "photo.jpg", "/data/files/scheduled_mms/m1/0_photo.jpg")
        val message =
            ScheduledMessage(
                id = "mms-1",
                address = "+79990001122",
                body = "",
                sendAtMillis = System.currentTimeMillis() + 60_000L,
                subject = "Тема",
                attachments = listOf(attachment),
            )

        scheduler.schedule(message)

        val alarm = shadowOf(alarmManager).scheduledAlarms.single()
        val intent = shadowOf(alarm.operationIntent()).savedIntent
        assertEquals(ScheduledSendReceiver.ACTION_SEND_SCHEDULED, intent.action)
        assertEquals("Тема", intent.getStringExtra(ScheduledSendReceiver.EXTRA_SUBJECT))
        val decoded = ScheduledMmsExtras.decode(intent.getStringArrayListExtra(ScheduledSendReceiver.EXTRA_ATTACHMENTS))
        assertEquals(listOf(attachment), decoded)
    }

    @Test
    fun `plain sms alarm has no mms extras and extras codec skips malformed entries`() {
        val message =
            ScheduledMessage(
                id = "sms-1",
                address = "+79990001122",
                body = "Текст",
                sendAtMillis = System.currentTimeMillis() + 60_000L,
            )

        scheduler.schedule(message)

        val intent = shadowOf(shadowOf(alarmManager).scheduledAlarms.single().operationIntent()).savedIntent
        assertEquals(null, intent.getStringExtra(ScheduledSendReceiver.EXTRA_SUBJECT))
        assertEquals(null, intent.getStringArrayListExtra(ScheduledSendReceiver.EXTRA_ATTACHMENTS))
        assertEquals(emptyList<ScheduledAttachment>(), ScheduledMmsExtras.decode(listOf("broken", "a\tb\tc\td")))
    }
}
