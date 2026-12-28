package com.m4isper.messagesapp.data.mms

import android.net.Uri
import android.telephony.SmsManager
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.MmsNotification
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MmsRepositoryImplTest {
    private class FakeDownloader : MmsDownloader {
        val calls = mutableListOf<Call>()
        var result = true
        var onDownload: (File) -> Unit = {}

        data class Call(
            val locationUrl: String,
            val file: File,
            val subscriptionId: Int?,
            val requestId: String,
        )

        override fun download(
            locationUrl: String,
            file: File,
            subscriptionId: Int?,
            requestId: String,
        ): Boolean {
            calls += Call(locationUrl, file, subscriptionId, requestId)
            if (result) onDownload(file)
            return result
        }
    }

    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val store = SharedPrefsMmsRequestStore(context)
    private val reports = SharedPrefsMmsReportStore(context)
    private val downloader = FakeDownloader()
    private var reportRowId: Long? = 501L
    private val repository =
        MmsRepositoryImpl(
            context = context,
            codec = MmsPduCodec(),
            requests = store,
            persistence = MmsPersistenceDataSource(context),
            downloader = downloader,
            reports = reports,
        )

    @Before
    fun setUp() {
        provider.onQuery = { call ->
            when {
                call.uri.toString().startsWith("content://mms-sms/threadID") -> cursorOf(mapOf("_id" to 77L))
                call.uri.toString() == "content://mms" && call.selection.orEmpty().contains("m_id") ->
                    reportRowId?.let { id -> cursorOf(mapOf("_id" to id)) }
                else -> null
            }
        }
        provider.onInsert = { uri, _ ->
            when (uri.toString()) {
                "content://mms" -> Uri.parse("content://mms/501")
                "content://mms/501/addr" -> Uri.parse("content://mms/501/addr/1")
                "content://mms/501/part" -> Uri.parse("content://mms/part/9001")
                else -> null
            }
        }
        shadowOf(
            context.contentResolver,
        ).registerOutputStream(Uri.parse("content://mms/part/9001"), ByteArrayOutputStream())
    }

    private fun notification(
        expiresAtMillis: Long? = System.currentTimeMillis() + 60_000L,
        locationUrl: String = MmsFixtures.LOCATION,
    ): MmsNotification =
        MmsNotification(
            locationUrl = locationUrl,
            transactionId = "54584e2d3432",
            from = MmsFixtures.SENDER,
            subject = MmsFixtures.SUBJECT,
            messageSizeBytes = 1000,
            expiresAtMillis = expiresAtMillis,
            subscriptionId = 5,
        )

    @Test
    fun `delivery and read reports update the matching sent mms`() =
        runTest {
            val delivery = repository.handleReport(MmsFixtures.deliveryReportPdu(context, messageId = "MSG-7"))
            assertEquals(true, delivery)
            assertEquals(mapOf(501L to DeliveryState.DELIVERED), reports.states.first())

            val read = repository.handleReport(MmsFixtures.readReportPdu(context, messageId = "MSG-7"))
            assertEquals(true, read)
            assertEquals(mapOf(501L to DeliveryState.READ), reports.states.first())

            val reportQuery = provider.queries.last { it.uri.toString() == "content://mms" }
            assertTrue(reportQuery.selection.orEmpty().contains("m_id = ?"))
            assertTrue(reportQuery.selectionArgs.contains("MSG-7"))
        }

    @Test
    fun `report for unknown message and non report pdu are ignored`() =
        runTest {
            reportRowId = null

            assertFalse(repository.handleReport(MmsFixtures.deliveryReportPdu(context)))
            assertFalse(repository.handleReport(MmsFixtures.notificationPdu(context)))
            assertFalse(repository.handleReport(byteArrayOf(1, 2, 3)))
            assertTrue(reports.states.first().isEmpty())
        }

    @Test
    fun `start download queues request and asks system service for the mms`() =
        runTest {
            val id = repository.startDownload(notification())

            assertNotNull(id)
            val call = downloader.calls.single()
            assertEquals(id, call.requestId)
            assertEquals(MmsFixtures.LOCATION, call.locationUrl)
            assertEquals(5, call.subscriptionId)
            assertTrue(call.file.exists())
            assertTrue(call.file.absolutePath.startsWith(File(context.filesDir, "mms").absolutePath))
            assertNotNull(store.get(requireNotNull(id)))
        }

    @Test
    fun `expired or blank notification is not downloaded`() =
        runTest {
            assertNull(repository.startDownload(notification(expiresAtMillis = System.currentTimeMillis() - 1)))
            assertNull(repository.startDownload(notification(locationUrl = "  ")))
            assertTrue(downloader.calls.isEmpty())
        }

    @Test
    fun `failed system start cleans the pending request`() =
        runTest {
            downloader.result = false

            assertNull(repository.startDownload(notification()))
            assertTrue(downloader.calls.isEmpty() || store.get(downloader.calls.single().requestId) == null)
        }

    @Test
    fun `complete download parses pdu persists mms and removes temporary file`() =
        runTest {
            downloader.onDownload = { file -> file.writeBytes(MmsFixtures.retrievedPdu(context)) }
            val id = requireNotNull(repository.startDownload(notification()))
            val file = downloader.calls.single().file

            val result = requireNotNull(repository.completeDownload(id))

            assertEquals(501L, result.mmsId)
            assertEquals(77L, result.threadId)
            assertEquals(MmsFixtures.SENDER, result.sender)
            assertEquals(MmsFixtures.TEXT, result.body)
            assertNull(store.get(id))
            assertFalse(file.exists())
        }

    @Test
    fun `corrupted downloaded pdu is dropped and cleaned`() =
        runTest {
            downloader.onDownload = { file -> file.writeBytes(byteArrayOf(1, 2, 3)) }
            val id = requireNotNull(repository.startDownload(notification()))
            val file = downloader.calls.single().file

            assertNull(repository.completeDownload(id))
            assertNull(store.get(id))
            assertFalse(file.exists())
            assertTrue(provider.inserts.isEmpty())
        }

    @Test
    fun `retryable failure keeps request until attempts are exhausted`() =
        runTest {
            val id = requireNotNull(repository.startDownload(notification()))

            assertTrue(repository.failDownload(id, SmsManager.MMS_ERROR_RETRY))
            assertEquals(1, requireNotNull(store.get(id)).attempts)

            assertTrue(repository.retryDownload(id))
            assertEquals(2, requireNotNull(store.get(id)).attempts)
            assertTrue(repository.failDownload(id, SmsManager.MMS_ERROR_RETRY))

            assertTrue(repository.retryDownload(id))
            assertEquals(3, store.get(id)?.attempts)
            assertFalse(repository.failDownload(id, SmsManager.MMS_ERROR_RETRY))
            assertNull(store.get(id))
            assertEquals(3, downloader.calls.size)
        }

    @Test
    fun `permanent failure removes request immediately and unknown ids are ignored`() =
        runTest {
            val id = requireNotNull(repository.startDownload(notification()))

            assertFalse(repository.failDownload(id, SmsManager.MMS_ERROR_INVALID_APN))
            assertNull(store.get(id))
            assertFalse(repository.failDownload("missing", SmsManager.MMS_ERROR_RETRY))
            assertFalse(repository.retryDownload("missing"))
            assertNull(repository.completeDownload("missing"))
        }

    @Test
    fun `retry does not start for expired request`() =
        runTest {
            val id = requireNotNull(repository.startDownload(notification()))
            val request = requireNotNull(store.get(id))
            store.put(request.copy(expiresAtMillis = System.currentTimeMillis() - 1))

            assertFalse(repository.retryDownload(id))
            assertNull(store.get(id))
            assertEquals(1, downloader.calls.size)
        }

    @Test
    fun `duplicate notification for the same location joins the pending request`() =
        runTest {
            val first = repository.startDownload(notification())
            val second = repository.startDownload(notification())

            assertEquals(first, second)
            assertEquals(1, downloader.calls.size)
            assertNotNull(first?.let(store::get))
        }
}
