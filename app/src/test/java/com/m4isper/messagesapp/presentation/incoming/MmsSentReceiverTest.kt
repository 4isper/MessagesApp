package com.m4isper.messagesapp.presentation.incoming

import android.app.AlarmManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.Telephony
import android.telephony.SmsManager
import com.m4isper.messagesapp.domain.model.MmsSendContract
import com.m4isper.messagesapp.testing.operationIntent
import com.m4isper.messagesapp.testing.receiveWithResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MmsSentReceiverTest {
    private val context = RuntimeEnvironment.getApplication()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val provider = RecordingProvider()
    private val deleted = mutableListOf<String>()
    private val updated = mutableListOf<Pair<String, ContentValues?>>()

    @Before
    fun setUp() {
        ShadowContentResolver.registerProviderInternal("mms", provider)
        provider.onQuery = { uri, projection ->
            if (uri.toString() == SYSTEM_ROW && projection?.contains("msg_box") == true) {
                MatrixCursor(arrayOf("msg_box")).apply { addRow(arrayOf<Any?>(Telephony.Mms.MESSAGE_BOX_FAILED)) }
            } else {
                null
            }
        }
        provider.onDelete = { uri ->
            deleted += uri.toString()
            1
        }
        provider.onUpdate = { uri, values ->
            updated += uri.toString() to values
            1
        }
    }

    @After
    fun tearDown() {
        VisibleChat.leave(THREAD_ID)
    }

    private fun requestIntent(): Intent =
        Intent(context, MmsSentReceiver::class.java).apply {
            action = MmsSendContract.ACTION_RESULT
            putExtra(MmsSendContract.EXTRA_REQUEST_ID, "req-1")
            putExtra(MmsSendContract.EXTRA_FILE_PATH, "")
            putExtra(MmsSendContract.EXTRA_MMS_ROW_ID, OUTBOX_ID)
            putExtra(MmsSendContract.EXTRA_THREAD_ID, THREAD_ID)
            putExtra(MmsSendContract.EXTRA_ADDRESS, ADDRESS)
            putExtra(MmsSendContract.EXTRA_ATTEMPTS, 1)
            putExtra(MmsSendContract.EXTRA_SYSTEM_ROW_URI, SYSTEM_ROW)
        }

    private fun tempFile(): File =
        File(File(context.filesDir, "mms"), "test_${System.nanoTime()}.pdu").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }

    private fun alarms(): List<ShadowAlarmManager.ScheduledAlarm> = shadowOf(alarmManager).scheduledAlarms

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("condition was not met in time", condition())
    }

    @Test
    fun `retryable failure keeps outbox row and file and schedules next attempt`() {
        val file = tempFile()
        val intent =
            requestIntent().apply {
                putExtra(MmsSendContract.EXTRA_FILE_PATH, file.absolutePath)
            }

        MmsSentReceiver().receiveWithResult(resultCode = SmsManager.MMS_ERROR_RETRY) {
            onReceive(context, intent)
        }
        waitUntil { alarms().isNotEmpty() }

        assertTrue(file.exists())
        assertTrue(deleted.contains(SYSTEM_ROW))
        assertFalse(updated.any { (uri, _) -> uri == "content://mms/$OUTBOX_ID" })
        val alarm = alarms().single()
        assertTrue(alarm.triggerAtMs >= System.currentTimeMillis() + 59_000L)
        val saved = shadowOf(alarm.operationIntent()).savedIntent
        assertEquals(MmsSendContract.ACTION_RETRY, saved.action)
        assertEquals(2, saved.getIntExtra(MmsSendContract.EXTRA_ATTEMPTS, 0))
        assertEquals(OUTBOX_ID, saved.getLongExtra(MmsSendContract.EXTRA_MMS_ROW_ID, -1L))
    }

    @Test
    fun `permanent failure marks outbox row failed and removes file and system row`() {
        VisibleChat.enter(THREAD_ID)
        val file = tempFile()
        val intent =
            requestIntent().apply {
                putExtra(MmsSendContract.EXTRA_FILE_PATH, file.absolutePath)
            }

        MmsSentReceiver().receiveWithResult(resultCode = SmsManager.MMS_ERROR_INVALID_APN) {
            onReceive(context, intent)
        }
        waitUntil {
            updated.isNotEmpty() &&
                !file.exists() &&
                alarms().any { alarm ->
                    shadowOf(alarm.operationIntent()).savedIntent?.action ==
                        AutoRetryReceiver.ACTION_AUTO_RETRY
                }
        }

        assertTrue(deleted.contains(SYSTEM_ROW))
        assertFalse(
            alarms().any { alarm ->
                shadowOf(alarm.operationIntent()).savedIntent?.action ==
                    MmsSendContract.ACTION_RETRY
            },
        )
        val autoRetry =
            alarms().single { alarm ->
                shadowOf(alarm.operationIntent()).savedIntent?.action ==
                    AutoRetryReceiver.ACTION_AUTO_RETRY
            }
        val autoRetryIntent = shadowOf(autoRetry.operationIntent()).savedIntent
        assertEquals(OUTBOX_ID, autoRetryIntent.getLongExtra(AutoRetryReceiver.EXTRA_MESSAGE_ID, -1L))
        assertTrue(autoRetryIntent.getBooleanExtra(AutoRetryReceiver.EXTRA_IS_MMS, false))
        val update =
            requireNotNull(updated.single { (uri, _) -> uri == "content://mms/$OUTBOX_ID" }.second)
        assertEquals(Telephony.Mms.MESSAGE_BOX_FAILED, update.getAsInteger(Telephony.Mms.MESSAGE_BOX))
    }

    private class RecordingProvider : ContentProvider() {
        var onQuery: (Uri, Array<out String>?) -> Cursor? = { _, _ -> null }
        var onDelete: (Uri) -> Int = { 0 }
        var onUpdate: (Uri, ContentValues?) -> Int = { _, _ -> 0 }

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = onQuery(uri, projection)

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = onDelete(uri)

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = onUpdate(uri, values)
    }

    private companion object {
        const val OUTBOX_ID = 501L
        const val THREAD_ID = 42L
        const val ADDRESS = "+79990001122"
        const val SYSTEM_ROW = "content://mms/700"
    }
}
