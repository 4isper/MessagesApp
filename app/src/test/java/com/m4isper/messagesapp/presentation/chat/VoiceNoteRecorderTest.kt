package com.m4isper.messagesapp.presentation.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceNoteRecorderTest {
    @Test
    fun `elapsed time is formatted as minutes and padded seconds`() {
        assertEquals("0:00", formatRecordingElapsed(0))
        assertEquals("0:05", formatRecordingElapsed(5))
        assertEquals("1:05", formatRecordingElapsed(65))
        assertEquals("12:00", formatRecordingElapsed(720))
    }

    @Test
    fun `negative elapsed clamps to zero`() {
        assertEquals("0:00", formatRecordingElapsed(-3))
    }
}
