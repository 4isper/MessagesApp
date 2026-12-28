package com.m4isper.messagesapp.data.retention

import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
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
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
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

    @Test
    fun `auto compress re-encodes photos only in mms older than thirty days`() =
        runTest {
            settings.setAutoCompressOldMmsPhotos(true)
            val resolver = application.contentResolver
            val original = gradientPng()
            val newPartUri = Uri.parse("content://mms/part/200")
            val written = ByteArrayOutputStream()
            shadowOf(resolver).registerInputStream(Uri.parse("content://mms/part/101"), ByteArrayInputStream(original))
            shadowOf(resolver).registerOutputStream(newPartUri, written)
            val oldSeconds = (now - 40L * DAY) / 1000L
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://mms" ->
                        cursorOf(
                            listOf("_id", "date"),
                            mapOf("_id" to 5L, "date" to oldSeconds),
                            mapOf("_id" to 6L, "date" to (now - DAY) / 1000L),
                        )
                    "content://mms/part" ->
                        cursorOf(
                            listOf("_id", "mid", "ct", "name", "cl", "cid"),
                            mapOf("_id" to 101L, "mid" to 5L, "ct" to "image/png", "name" to "old.png"),
                            mapOf("_id" to 102L, "mid" to 6L, "ct" to "image/png", "name" to "new.png"),
                        )
                    else -> null
                }
            }
            provider.onInsert = { uri, _ -> if (uri.toString() == "content://mms/5/part") newPartUri else null }
            provider.onDelete = { 1 }

            cleaner.clean(now)

            assertEquals(
                "content://mms/5/part",
                provider.inserts
                    .single()
                    .uri
                    .toString(),
            )
            assertEquals(listOf("content://mms/part/101"), provider.deletes.map { it.uri.toString() })
            assertTrue(written.size() > 0)
            assertTrue(written.size() < original.size)
        }

    private fun gradientPng(): ByteArray {
        val size = 1200
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = Color.rgb(x * 255 / size, y * 255 / size, (x + y) * 255 / (size * 2))
            }
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        return output.toByteArray()
    }

    private companion object {
        const val HOUR = 60L * 60L * 1000L
        const val DAY = 24L * HOUR
    }
}
