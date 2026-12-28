package com.m4isper.messagesapp.data.media

import android.content.ContentResolver
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MediaDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val resolver: ContentResolver = context.contentResolver
    private lateinit var provider: FakeProvider
    private lateinit var source: MediaDataSource

    @Before
    fun setUp() {
        provider = registerFakeProvider("mms")
        source = MediaDataSource(resolver)
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://mms" ->
                    cursorOf(
                        listOf("_id", "thread_id", "date"),
                        mapOf("_id" to 10L, "thread_id" to 1L, "date" to 200L),
                        mapOf("_id" to 11L, "thread_id" to 2L, "date" to 100L),
                        mapOf("_id" to 12L, "thread_id" to 1L, "date" to 300L),
                    )
                "content://mms/part" ->
                    cursorOf(
                        listOf("_id", "mid", "ct", "name"),
                        mapOf("_id" to 101L, "mid" to 10L, "ct" to "image/jpeg", "name" to "photo.jpg"),
                        mapOf("_id" to 102L, "mid" to 10L, "ct" to "text/plain", "name" to null),
                        mapOf("_id" to 103L, "mid" to 10L, "ct" to "application/smil", "name" to "smil.xml"),
                        mapOf("_id" to 104L, "mid" to 10L, "ct" to "audio/mp4", "name" to "voice.m4a"),
                        mapOf("_id" to 105L, "mid" to 11L, "ct" to "application/pdf", "name" to "doc.pdf"),
                        mapOf("_id" to 106L, "mid" to 11L, "ct" to "image/png", "name" to ""),
                        mapOf("_id" to 107L, "mid" to 99L, "ct" to "image/jpeg", "name" to "orphan.jpg"),
                        mapOf("_id" to 108L, "mid" to 12L, "ct" to "text/plain", "name" to null),
                    )
                else -> null
            }
        }
    }

    @Test
    fun `loads non-text mms parts sorted newest first with thread and date`() {
        val items = source.loadMedia()

        assertEquals(listOf(104L, 101L, 106L, 105L), items.map { it.partId })
        val voice = items.first { it.partId == 104L }
        assertEquals(10L, voice.mmsId)
        assertEquals(1L, voice.threadId)
        assertEquals("audio/mp4", voice.contentType)
        assertEquals("voice.m4a", voice.fileName)
        assertEquals(200_000L, voice.dateMillis)
        assertTrue(voice.attachment.isAudio)
        assertTrue(items.first { it.partId == 101L }.attachment.isImage)
        val pdf = items.first { it.partId == 105L }
        assertEquals("application/pdf", pdf.contentType)
        assertEquals(100_000L, pdf.dateMillis)
        assertEquals(2L, pdf.threadId)
    }

    @Test
    fun `provider errors return an empty list instead of failing`() {
        provider.onQuery = { throw SecurityException("denied") }

        assertTrue(source.loadMedia().isEmpty())
    }
}
