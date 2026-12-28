package com.m4isper.messagesapp.presentation.chat

import android.app.AlarmManager
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.testing.operationIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReplyReminderAlarmTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private fun alarms(): List<ShadowAlarmManager.ScheduledAlarm> = shadowOf(alarmManager).scheduledAlarms

    @Test
    fun `schedule sets an alarm with chat extras and cancel removes it`() {
        val triggerAt = System.currentTimeMillis() + 60_000L
        ReplyReminderScheduler.schedule(context, 7L, "+79990001122", "Анна", triggerAt)

        val alarm = alarms().single()
        assertEquals(triggerAt, alarm.triggerAtMs)
        val intent = shadowOf(alarm.operationIntent()).savedIntent
        assertEquals(ReplyReminderScheduler.ACTION_REPLY_REMINDER, intent.action)
        assertEquals(7L, intent.getLongExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, -1L))
        assertEquals("+79990001122", intent.getStringExtra(IncomingSmsNotifier.EXTRA_ADDRESS))
        assertEquals("Анна", intent.getStringExtra(IncomingSmsNotifier.EXTRA_TITLE))

        ReplyReminderScheduler.cancel(context, 7L)
        assertTrue(alarms().isEmpty())
    }
}
