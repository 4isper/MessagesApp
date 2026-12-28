package com.m4isper.messagesapp.presentation.chat.components

import com.m4isper.messagesapp.domain.model.MmsAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFormatTest {
    @Test
    fun `audio duration formats minutes and seconds with zero padding`() {
        assertEquals("0:00", formatAudioTime(0L))
        assertEquals("0:00", formatAudioTime(-500L))
        assertEquals("0:07", formatAudioTime(7_400L))
        assertEquals("1:05", formatAudioTime(65_000L))
        assertEquals("12:03", formatAudioTime(723_999L))
    }

    @Test
    fun `audio attachments are recognised by mime type or extension`() {
        assertTrue(MmsAttachment(1L, "audio/mp4", "voice.m4a").isAudio)
        assertTrue(MmsAttachment(2L, "application/octet-stream", "voice.m4a").isAudio)
        assertTrue(MmsAttachment(3L, "application/octet-stream", "clip.3GP").isAudio)
        assertFalse(MmsAttachment(4L, "image/jpeg", "photo.jpg").isAudio)
        assertFalse(MmsAttachment(5L, "application/pdf", "doc.pdf").isAudio)
        assertFalse(MmsAttachment(6L, "text/plain", "notes.txt").isAudio)
    }
}
