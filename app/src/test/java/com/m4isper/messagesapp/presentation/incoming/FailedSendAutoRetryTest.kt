package com.m4isper.messagesapp.presentation.incoming

import android.app.AlarmManager
import com.m4isper.messagesapp.data.retry.SharedPrefsAutoRetryStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.operationIntent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class FailedSendAutoRetryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val store = SharedPrefsAutoRetryStore(context)
    private val settings = FakeSettingsStore()
    private val scheduler = AutoRetryAlarmScheduler(context)
    private val autoRetry = FailedSendAutoRetry(settings, store, scheduler)

    private fun retryAlarms(): List<ShadowAlarmManager.ScheduledAlarm> =
        shadowOf(alarmManager)
            .scheduledAlarms
            .filter { alarm ->
                shadowOf(alarm.operationIntent()).savedIntent?.action ==
                    AutoRetryReceiver.ACTION_AUTO_RETRY
            }

    @Test
    fun `failures are retried three times with growing delays and then given up`() =
        runTest {
            val first = System.currentTimeMillis()
            assertTrue(autoRetry.scheduleNext(threadId = 7L, messageId = 42L, isMms = false))
            val alarm1 = retryAlarms().single()
            assertTrue(alarm1.triggerAtMs >= first + 60_000L)
            val intent1 = shadowOf(alarm1.operationIntent()).savedIntent
            assertEquals(7L, intent1.getLongExtra(AutoRetryReceiver.EXTRA_THREAD_ID, -1L))
            assertEquals(42L, intent1.getLongExtra(AutoRetryReceiver.EXTRA_MESSAGE_ID, -1L))
            assertFalse(intent1.getBooleanExtra(AutoRetryReceiver.EXTRA_IS_MMS, true))
            assertEquals(1, store.attempts("sms-42"))

            val second = System.currentTimeMillis()
            assertTrue(autoRetry.scheduleNext(threadId = 7L, messageId = 42L, isMms = false))
            val alarm2 = retryAlarms().single()
            assertTrue(alarm2.triggerAtMs >= second + 5 * 60_000L)
            assertEquals(2, store.attempts("sms-42"))

            val third = System.currentTimeMillis()
            assertTrue(autoRetry.scheduleNext(threadId = 7L, messageId = 42L, isMms = false))
            val alarm3 = retryAlarms().single()
            assertTrue(alarm3.triggerAtMs >= third + 30 * 60_000L)
            assertEquals(3, store.attempts("sms-42"))

            assertFalse(autoRetry.scheduleNext(threadId = 7L, messageId = 42L, isMms = false))
            assertEquals(0, store.attempts("sms-42"))
            assertEquals(1, retryAlarms().size)
        }

    @Test
    fun `clear removes attempts and cancels the pending alarm`() =
        runTest {
            assertTrue(autoRetry.scheduleNext(threadId = 7L, messageId = 42L, isMms = true))
            assertEquals(1, store.attempts("mms-42"))
            val intent = shadowOf(retryAlarms().single().operationIntent()).savedIntent
            assertTrue(intent.getBooleanExtra(AutoRetryReceiver.EXTRA_IS_MMS, false))

            autoRetry.clear(messageId = 42L, isMms = true)

            assertEquals(0, store.attempts("mms-42"))
            assertTrue(retryAlarms().isEmpty())
        }

    @Test
    fun `disabled setting schedules nothing and does not count attempts`() =
        runTest {
            settings.state.value = settings.state.value.copy(autoRetryFailed = false)

            assertFalse(autoRetry.scheduleNext(threadId = 7L, messageId = 42L, isMms = false))

            assertEquals(0, store.attempts("sms-42"))
            assertTrue(retryAlarms().isEmpty())
        }
}
