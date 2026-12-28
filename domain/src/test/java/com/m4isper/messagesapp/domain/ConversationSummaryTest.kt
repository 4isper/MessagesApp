package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConversationSummaryTest {
    @Test
    fun `title falls back to the number when there is no contact name`() {
        val conversation = conversation(Participant(address = "+79990001122"))
        assertEquals("+79990001122", conversation.title)
        assertFalse(conversation.isGroup)
    }

    @Test
    fun `title prefers the contact name`() {
        val conversation = conversation(Participant(address = "+79990001122", displayName = "Анна"))
        assertEquals("Анна", conversation.title)
    }

    @Test
    fun `group title joins participants`() {
        val conversation =
            conversation(
                Participant(address = "1", displayName = "Иван"),
                Participant(address = "2", displayName = "Мария"),
            )
        assertTrue(conversation.isGroup)
        assertEquals("Иван, Мария", conversation.title)
    }

    @Test
    fun `blank display name does not hide the number`() {
        val participant = Participant(address = "+79990001122", displayName = "  ")
        assertEquals("+79990001122", participant.label)
    }

    @Test
    fun `unread flag follows the counter`() {
        assertFalse(conversation(Participant(address = "1")).copy(unreadCount = 0).hasUnread)
        assertTrue(conversation(Participant(address = "1")).copy(unreadCount = 3).hasUnread)
    }

    private fun conversation(vararg participants: Participant) =
        ConversationSummary(
            threadId = 1L,
            participants = participants.toList(),
            snippet = "",
            dateMillis = 0L,
            unreadCount = 0,
            messageCount = 0,
        )
}
