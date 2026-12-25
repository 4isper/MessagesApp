package com.m4isper.messagesapp.presentation.chat

import android.app.AlarmManager
import android.content.Intent
import com.m4isper.messagesapp.data.scheduled.SharedPrefsScheduledStore
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.testing.operationIntent
import com.m4isper.messagesapp.testing.receiveWithResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScheduledSendAlarmTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val scheduler = ScheduledSendAlarmScheduler(context)

    private fun scheduledAlarms(): List<ShadowAlarmManager.ScheduledAlarm> = shadowOf(alarmManager).scheduledAlarms

    /** Только будильники отложенных SMS: после перезагрузки приёмник ставит ещё и будильник очистки. */
    private fun sendAlarms(): List<ShadowAlarmManager.ScheduledAlarm> =
        scheduledAlarms().filter { alarm ->
            shadowOf(alarm.operationIntent()).savedIntent?.action == ScheduledSendReceiver.ACTION_SEND_SCHEDULED
        }

    @Test
    fun `schedule places an allow-while-idle alarm with retry and send extras`() {
        val sendAt = System.currentTimeMillis() + 120_000L
        val message =
            ScheduledMessage(
                id = "scheduled-1",
                address = "+79990001122",
                body = "Текст",
                sendAtMillis = sendAt,
                subscriptionId = 2,
                threadId = 7L,
            )

        scheduler.schedule(message)

        val alarm = scheduledAlarms().single()
        assertEquals(sendAt, alarm.triggerAtMs)
        assertTrue(alarm.isAllowWhileIdle)
        val intent = shadowOf(alarm.operationIntent()).savedIntent
        assertEquals(ScheduledSendReceiver.ACTION_SEND_SCHEDULED, intent.action)
        assertEquals("scheduled-1", intent.getStringExtra(ScheduledSendReceiver.EXTRA_ID))
        assertEquals("+79990001122", intent.getStringExtra(ScheduledSendReceiver.EXTRA_ADDRESS))
        assertEquals("Текст", intent.getStringExtra(ScheduledSendReceiver.EXTRA_BODY))
        assertEquals(2, intent.getIntExtra(ScheduledSendReceiver.EXTRA_SUBSCRIPTION_ID, -1))
        assertEquals(7L, intent.getLongExtra(ScheduledSendReceiver.EXTRA_THREAD_ID, -1L))
        assertEquals(sendAt, intent.getLongExtra(ScheduledSendReceiver.EXTRA_SEND_AT, 0L))

        scheduler.cancel(message.id)
        assertTrue(scheduledAlarms().isEmpty())
    }

    @Test
    fun `rejection retry replaces the alarm with a later one minute trigger`() {
        val before = System.currentTimeMillis()
        val message =
            ScheduledMessage(
                id = "scheduled-2",
                address = "+79990001122",
                body = "Текст",
                sendAtMillis = before - 1_000L,
            )

        scheduler.scheduleRetry(message)

        val alarm = scheduledAlarms().single()
        assertTrue(alarm.triggerAtMs >= before + ScheduledSendAlarmScheduler.RETRY_DELAY_MS)
    }

    @Test
    fun `boot receiver restores alarms for persisted scheduled messages`() {
        val message =
            ScheduledMessage(
                id = "scheduled-boot",
                address = "+79990001122",
                body = "После перезагрузки",
                sendAtMillis = System.currentTimeMillis() + 600_000L,
            )
        runBlocking { SharedPrefsScheduledStore(context).add(message) }

        ScheduledSendBootReceiver().receiveWithResult {
            onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        }
        waitUntil { sendAlarms().isNotEmpty() }

        val intent = shadowOf(sendAlarms().single().operationIntent()).savedIntent
        assertEquals("scheduled-boot", intent.getStringExtra(ScheduledSendReceiver.EXTRA_ID))
        assertEquals(message.sendAtMillis, sendAlarms().single().triggerAtMs)
    }

    @Test
    fun `boot receiver ignores unrelated broadcasts`() {
        ScheduledSendBootReceiver().receiveWithResult {
            onReceive(context, Intent(Intent.ACTION_PACKAGE_ADDED))
        }
        assertTrue(scheduledAlarms().isEmpty())
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("condition was not met in time", condition())
    }

    @Test
    fun `selected weekdays survive in alarm extras`() {
        val message =
            ScheduledMessage(
                id = "scheduled-days",
                address = "+79990001122",
                body = "По дням",
                sendAtMillis = System.currentTimeMillis() + 60_000L,
                repeat = RepeatRule.SELECTED_DAYS,
                repeatDays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            )

        scheduler.schedule(message)

        val intent = shadowOf(shadowOf(alarmManager).scheduledAlarms.single().operationIntent()).savedIntent
        assertEquals(RepeatRule.SELECTED_DAYS.name, intent.getStringExtra(ScheduledSendReceiver.EXTRA_REPEAT))
        assertEquals("MONDAY,FRIDAY", intent.getStringExtra(ScheduledSendReceiver.EXTRA_REPEAT_DAYS))
        scheduler.cancel(message.id)
        assertTrue(scheduledAlarms().isEmpty())
    }
}
