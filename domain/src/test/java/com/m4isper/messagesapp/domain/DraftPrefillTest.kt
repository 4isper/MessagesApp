package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.mergeDraftPrefill
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DraftPrefillTest {
    @Test
    fun `empty draft takes the forwarded text`() {
        assertEquals("Переслано", mergeDraftPrefill("", "Переслано"))
    }

    @Test
    fun `existing draft keeps its text and appends forwarded below`() {
        assertEquals("Черновик\nПереслано", mergeDraftPrefill("Черновик  ", "Переслано"))
    }

    @Test
    fun `null prefill leaves draft untouched`() {
        assertEquals("Черновик", mergeDraftPrefill("Черновик", null))
    }
}
