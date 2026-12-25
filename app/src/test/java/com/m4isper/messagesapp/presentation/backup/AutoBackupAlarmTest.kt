package com.m4isper.messagesapp.presentation.backup

import android.app.AlarmManager
import android.content.Intent
import com.m4isper.messagesapp.data.settings.SharedPrefsSettingsStore
import com.m4isper.messagesapp.presentation.chat.ScheduledSendBootReceiver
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoBackupAlarmTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val day = 24L * 60L * 60L * 1000L

    private fun backupAlarms(): List<ShadowAlarmManager.ScheduledAlarm> =
        shadowOf(alarmManager)
            .scheduledAlarms
            .filter { alarm ->
                shadowOf(alarm.operationIntent()).savedIntent?.action == AutoBackupReceiver.ACTION_BACKUP
            }

    @Test
    fun `schedule places an allow-while-idle alarm one interval ahead`() {
        val before = System.currentTimeMillis()
        AutoBackupAlarmScheduler.schedule(context, intervalDays = 7)

        val alarm = backupAlarms().single()
        assertTrue(alarm.isAllowWhileIdle)
        assertTrue(alarm.triggerAtMs >= before + 7 * day)
        assertTrue(alarm.triggerAtMs <= System.currentTimeMillis() + 7 * day)
    }

    @Test
    fun `turning auto backup off cancels its alarm`() {
        AutoBackupAlarmScheduler.schedule(context, intervalDays = 1)
        assertEquals(1, backupAlarms().size)

        AutoBackupAlarmScheduler.schedule(context, intervalDays = 0)
        assertTrue(backupAlarms().isEmpty())
    }

    @Test
    fun `boot receiver restores the auto backup alarm from saved settings`() {
        runBlocking { SharedPrefsSettingsStore(context).setAutoBackupIntervalDays(1) }

        ScheduledSendBootReceiver().receiveWithResult {
            onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        }
        waitUntil { backupAlarms().isNotEmpty() }

        assertTrue(backupAlarms().single().triggerAtMs > System.currentTimeMillis())
    }

    @Test
    fun `receiver without a folder finishes quietly and reschedules for the saved interval`() {
        runBlocking { SharedPrefsSettingsStore(context).setAutoBackupIntervalDays(7) }

        AutoBackupReceiver().receiveWithResult {
            onReceive(context, Intent(AutoBackupReceiver.ACTION_BACKUP))
        }
        waitUntil { backupAlarms().isNotEmpty() }

        assertTrue(backupAlarms().single().triggerAtMs >= System.currentTimeMillis() + 7 * day - 1_000L)
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("condition was not met in time", condition())
    }
}
