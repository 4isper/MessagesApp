package com.m4isper.messagesapp.data.retention

import android.content.ContentUris
import com.m4isper.messagesapp.data.settings.SharedPrefsSettingsStore
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class RetentionCleanerTest {
    private val application = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms")
    private val settings = SharedPrefsSettingsStore(application)
    private val cleaner = RetentionCleaner(application, settings)
    private val now = System.currentTimeMillis()

    private fun deletedUris(): List<String> = provider.deletes.map { it.uri.toString() }

    @Test
    fun `off settings delete nothing and skip provider queries`() =
        runTest {
            val deleted = cleaner.clean(now)

            assertEquals(0, deleted)
            assertTrue(provider.queries.isEmpty())
            assertTrue(provider.deletes.isEmpty())
        }

    @Test
    fun `retention deletes only sms and mms older than the chosen period`() =
        runTest {
            settings.setRetentionDays(30)
            provider.onQuery = { call ->
                if (call.uri == SmsUris.SMS) {
                    cursorOf(
                        mapOf("_id" to 1L, "body" to "Старое", "date" to now - 31L * DAY),
                        mapOf("_id" to 2L, "body" to "Свежее", "date" to now - 29L * DAY),
                    )
                } else {
                    // Провайдер сам применяет selection по дате: фейк возвращает только старую строку.
                    cursorOf(mapOf("_id" to 10L, "date" to now - 40L * DAY))
                }
            }
            provider.onDelete = { 1 }

            val deleted = cleaner.clean(now)

            assertEquals(2, deleted)
            assertEquals(
                listOf(
                    ContentUris.withAppendedId(SmsUris.SMS, 1L).toString(),
                    ContentUris.withAppendedId(SmsUris.MMS, 10L).toString(),
                ),
                deletedUris(),
            )
            val mmsQuery = provider.queries.first { it.uri == SmsUris.MMS }
            assertEquals(listOf((now - 30L * DAY).toString()), mmsQuery.selectionArgs)
        }

    @Test
    fun `auto delete otp removes old codes but keeps regular sms`() =
        runTest {
            settings.setAutoDeleteOtp(true)
            provider.onQuery = { call ->
                if (call.uri == SmsUris.SMS) {
                    cursorOf(
                        mapOf("_id" to 1L, "body" to "Код подтверждения 4321", "date" to now - 25L * HOUR),
                        mapOf("_id" to 2L, "body" to "Код 9876", "date" to now - 23L * HOUR),
                        mapOf("_id" to 3L, "body" to "Привет", "date" to now - 25L * HOUR),
                    )
                } else {
                    cursorOf()
                }
            }
            provider.onDelete = { 1 }

            val deleted = cleaner.clean(now)

            assertEquals(1, deleted)
            assertEquals(listOf(ContentUris.withAppendedId(SmsUris.SMS, 1L).toString()), deletedUris())
        }

    @Test
    fun `stale temporary mms files are removed while fresh ones stay`() =
        runTest {
            val dir = File(application.filesDir, "mms").apply { mkdirs() }
            val stale = File(dir, "incoming_old.pdu").apply { writeBytes(byteArrayOf(1)) }
            val fresh = File(dir, "outgoing_new.pdu").apply { writeBytes(byteArrayOf(1)) }
            stale.setLastModified(now - 8L * DAY)
            fresh.setLastModified(now - HOUR)

            cleaner.clean(now)

            assertFalse(stale.exists())
            assertTrue(fresh.exists())
        }

    private companion object {
        const val HOUR = 60L * 60L * 1000L
        const val DAY = 24L * HOUR
    }
}
