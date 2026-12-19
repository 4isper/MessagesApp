package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DraftSnippetsTest {
    private fun conversation(threadId: Long = 5L) =
        ConversationSummary(
            threadId = threadId,
            participants = listOf(Participant(address = "+79990000005")),
            snippet = "Последнее сообщение",
            dateMillis = 100L,
            unreadCount = 0,
            messageCount = 1,
        )

    @Test
    fun `draft for the thread is attached to the row`() {
        val rows = listOf(conversation()).withDraftSnippets(mapOf("thread:5" to "Черновик"))

        assertEquals("Черновик", rows.single().draft)
    }

    @Test
    fun `rows without a draft stay untouched`() {
        val rows = listOf(conversation()).withDraftSnippets(mapOf("thread:9" to "Чужой"))

        assertNull(rows.single().draft)
        assertEquals("Последнее сообщение", rows.single().snippet)
    }
}
