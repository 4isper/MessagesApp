package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChatSearchTest {
    private fun message(
        id: Long,
        body: String,
    ) = Message(
        id = id,
        threadId = 1L,
        address = "+79990001122",
        body = body,
        timestampMillis = id,
        direction = MessageDirection.INCOMING,
        status = MessageStatus.RECEIVED,
        isRead = true,
    )

    @Test
    fun `matches message keys by body ignoring case`() {
        val messages = listOf(message(1, "Привет мир"), message(2, "МИР большой"), message(3, "другое"))
        assertEquals(listOf("sms-1", "sms-2"), matchMessageKeys(messages, "мир"))
        assertEquals(emptyList<String>(), matchMessageKeys(messages, "   "))
        assertEquals(emptyList<String>(), matchMessageKeys(null, "мир"))
    }

    @Test
    fun `safe match index stays inside the matches list`() {
        assertEquals(0, safeMatchIndex(index = 5, matchesCount = 0))
        assertEquals(2, safeMatchIndex(index = 5, matchesCount = 3))
        assertEquals(0, safeMatchIndex(index = -1, matchesCount = 3))
    }
}
