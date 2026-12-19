package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.draftKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class DraftKeyTest {
    @Test
    fun `existing thread is keyed by thread id`() {
        assertEquals("thread:42", draftKey(threadId = 42L, address = "+79990001122"))
    }

    @Test
    fun `new conversation is keyed by normalized address`() {
        assertEquals("address:+79990001122", draftKey(threadId = null, address = "  +79990001122 "))
    }

    @Test
    fun `zero thread id falls back to the address`() {
        assertEquals("address:+79990001122", draftKey(threadId = 0L, address = "+79990001122"))
    }

    @Test
    fun `address key ignores letter case`() {
        assertEquals(draftKey(threadId = null, address = "ABC123"), draftKey(threadId = null, address = "abc123"))
    }

    @Test
    fun `thread and address keys never collide`() {
        assertNotEquals(draftKey(threadId = 1L, address = "1"), draftKey(threadId = null, address = "1"))
    }
}
