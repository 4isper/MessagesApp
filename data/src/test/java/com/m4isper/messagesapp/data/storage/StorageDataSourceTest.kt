package com.m4isper.messagesapp.data.storage

import android.content.ContentResolver
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class StorageDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val resolver: ContentResolver = context.contentResolver
    private lateinit var provider: FakeProvider
    private lateinit var source: StorageDataSource

    @Before
    fun setUp() {
        provider = registerFakeProvider("sms", "mms", "mms-sms")
        source = StorageDataSource(resolver)
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" ->
                    cursorOf(
                        listOf("thread_id"),
                        mapOf("thread_id" to 1L),
                        mapOf("thread_id" to 1L),
                        mapOf("thread_id" to 2L),
                    )
                "content://mms" ->
                    cursorOf(
                        listOf("_id", "thread_id"),
                        mapOf("_id" to 10L, "thread_id" to 1L),
                        mapOf("_id" to 11L, "thread_id" to 2L),
                    )
                "content://mms/part" -> partCursor(call.selectionArgs.firstOrNull())
                else -> null
            }
        }
        shadowOf(resolver).registerInputStream(
            android.net.Uri.parse("content://mms/part/101"),
            ByteArrayInputStream(ByteArray(5)),
        )
        shadowOf(resolver).registerInputStream(
            android.net.Uri.parse("content://mms/part/102"),
            ByteArrayInputStream(ByteArray(3)),
        )
    }

    private fun partCursor(mmsId: String?) =
        when (mmsId) {
            "10" ->
                cursorOf(
                    listOf("_id", "ct"),
                    mapOf("_id" to 100L, "ct" to "text/plain"),
                    mapOf("_id" to 101L, "ct" to "image/jpeg"),
                )
            "11" ->
                cursorOf(
                    listOf("_id", "ct"),
                    mapOf("_id" to 102L, "ct" to "audio/mp4"),
                    mapOf("_id" to 103L, "ct" to "text/plain"),
                )
            else ->
                cursorOf(
                    listOf("_id", "ct"),
                    mapOf("_id" to 100L, "ct" to "text/plain"),
                    mapOf("_id" to 101L, "ct" to "image/jpeg"),
                    mapOf("_id" to 102L, "ct" to "audio/mp4"),
                    mapOf("_id" to 103L, "ct" to "text/plain"),
                )
        }

    @Test
    fun `usage counts sms mms and attachment bytes per thread`() {
        val usage = source.loadUsage()

        assertEquals(3, usage.smsCount)
        assertEquals(2, usage.mmsCount)
        assertEquals(2, usage.attachmentCount)
        assertEquals(8L, usage.attachmentBytes)
        assertEquals(1, usage.photoCount)
        assertEquals(5L, usage.photoBytes)
        assertEquals(2, usage.threads.size)
        val thread1 = usage.threads.single { it.threadId == 1L }
        assertEquals(2, thread1.smsCount)
        assertEquals(1, thread1.mmsCount)
        assertEquals(1, thread1.attachmentCount)
        assertEquals(5L, thread1.attachmentBytes)
        assertEquals(1, thread1.photoCount)
        assertEquals(5L, thread1.photoBytes)
        val thread2 = usage.threads.single { it.threadId == 2L }
        assertEquals(1, thread2.smsCount)
        assertEquals(1, thread2.mmsCount)
        assertEquals(3L, thread2.attachmentBytes)
        assertEquals(0, thread2.photoCount)
        assertEquals(0L, thread2.photoBytes)
    }

    @Test
    fun `deleting attachments removes only non-text parts`() {
        provider.onDelete = { 1 }

        assertTrue(source.deleteMmsAttachments())
        assertEquals(
            setOf("content://mms/part/101", "content://mms/part/102"),
            provider.deletes.map { it.uri.toString() }.toSet(),
        )
    }

    @Test
    fun `deleting all messages clears sms and mms tables`() {
        provider.onDelete = { 1 }

        assertTrue(source.deleteAllMessages())
        assertEquals(
            setOf("content://sms", "content://mms"),
            provider.deletes.map { it.uri.toString() }.toSet(),
        )
    }

    @Test
    fun `security error reports failure`() {
        provider.onDelete = { throw SecurityException("denied") }

        assertFalse(source.deleteAllMessages())
        assertFalse(source.deleteMmsAttachments())
    }
}
