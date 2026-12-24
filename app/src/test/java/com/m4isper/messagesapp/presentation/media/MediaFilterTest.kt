package com.m4isper.messagesapp.presentation.media

import com.m4isper.messagesapp.domain.model.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFilterTest {
    private val image =
        MediaEntry(MediaItem(1L, 10L, 7L, "image/jpeg", "photo.jpg", 300L), "Анна")
    private val audio =
        MediaEntry(MediaItem(2L, 10L, 7L, "audio/mp4", "voice.m4a", 250L), "Анна")
    private val file =
        MediaEntry(MediaItem(3L, 11L, 8L, "application/pdf", "doc.pdf", 200L), "Борис")
    private val items = listOf(image, audio, file)

    @Test
    fun `all filter keeps items in order`() {
        assertEquals(items, filterMedia(items, MediaFilter.ALL))
    }

    @Test
    fun `image audio and files filters split attachments by type`() {
        assertEquals(listOf(image), filterMedia(items, MediaFilter.IMAGES))
        assertEquals(listOf(audio), filterMedia(items, MediaFilter.AUDIO))
        assertEquals(listOf(file), filterMedia(items, MediaFilter.FILES))
    }

    @Test
    fun `period filters items by rolling window and keeps order`() {
        val now = 1_000_000_000_000L

        fun entry(
            partId: Long,
            ageDays: Long,
            contentType: String = "image/jpeg",
        ) = MediaEntry(
            MediaItem(partId, 10L, 7L, contentType, "file$partId", now - ageDays * MILLIS_PER_DAY),
            "Анна",
        )
        val recent =
            listOf(
                entry(1L, 0),
                entry(2L, 2),
                entry(3L, 10),
                entry(4L, 60),
                entry(5L, 400),
            )
        val undated = MediaEntry(MediaItem(6L, 11L, 8L, "application/pdf", "old.pdf", 0L), "Борис")

        assertEquals(listOf(1L), filterMedia(recent, MediaFilter.ALL, MediaPeriod.DAY, now).map { it.item.partId })
        assertEquals(listOf(1L, 2L), filterMedia(recent, MediaFilter.ALL, MediaPeriod.WEEK, now).map { it.item.partId })
        assertEquals(
            listOf(1L, 2L, 3L),
            filterMedia(recent, MediaFilter.ALL, MediaPeriod.MONTH, now).map { it.item.partId },
        )
        assertEquals(
            listOf(1L, 2L, 3L, 4L),
            filterMedia(recent, MediaFilter.ALL, MediaPeriod.YEAR, now).map { it.item.partId },
        )
        assertEquals(recent, filterMedia(recent, MediaFilter.ALL, MediaPeriod.ALL, now))
        assertTrue(filterMedia(listOf(undated), MediaFilter.ALL, MediaPeriod.YEAR, now).isEmpty())
        assertEquals(
            listOf(1L),
            filterMedia(
                listOf(entry(1L, 0, "audio/mp4"), entry(2L, 20)),
                MediaFilter.AUDIO,
                MediaPeriod.WEEK,
                now,
            ).map { it.item.partId },
        )
    }

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L
    }
}
