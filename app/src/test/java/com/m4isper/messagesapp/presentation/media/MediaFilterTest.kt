package com.m4isper.messagesapp.presentation.media

import com.m4isper.messagesapp.domain.model.MediaItem
import org.junit.Assert.assertEquals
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
}
