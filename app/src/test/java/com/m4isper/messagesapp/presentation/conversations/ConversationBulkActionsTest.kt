package com.m4isper.messagesapp.presentation.conversations

import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationBulkActionsTest {
    private fun conversation(
        threadId: Long,
        unread: Int,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId")),
        snippet = "Привет",
        dateMillis = threadId,
        unreadCount = unread,
        messageCount = 1,
    )

    @Test
    fun `unread thread ids cover active and archived chats only`() {
        val list =
            ConversationList(
                active = listOf(conversation(1L, 2), conversation(2L, 0), conversation(3L, 1)),
                archived = listOf(conversation(4L, 1), conversation(5L, 0)),
                blocked = listOf(conversation(6L, 1)),
                spam = listOf(conversation(7L, 4)),
                locked = listOf(conversation(8L, 1)),
                snoozed = listOf(conversation(9L, 2)),
            )

        assertEquals(setOf(1L, 3L, 4L), list.unreadThreadIds())
        assertEquals(emptySet<Long>(), ConversationList().unreadThreadIds())
    }
}
