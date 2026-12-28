package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.selectShortcutConversations
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ShortcutConversationsTest {
    private fun conversation(
        threadId: Long,
        unreadCount: Int,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000000$threadId")),
        snippet = "snippet $threadId",
        dateMillis = threadId,
        unreadCount = unreadCount,
        messageCount = 1,
    )

    private val readNewest = conversation(threadId = 1L, unreadCount = 0)
    private val unreadOld = conversation(threadId = 2L, unreadCount = 3)
    private val readMiddle = conversation(threadId = 3L, unreadCount = 0)
    private val unreadRecent = conversation(threadId = 4L, unreadCount = 1)
    private val conversations = listOf(readNewest, unreadOld, readMiddle, unreadRecent)

    @Test
    fun `puts unread conversations first keeping list order`() {
        val selected = selectShortcutConversations(conversations, limit = 3)

        assertEquals(listOf(unreadOld, unreadRecent, readNewest), selected)
    }

    @Test
    fun `respects limit`() {
        assertEquals(2, selectShortcutConversations(conversations, limit = 2).size)
    }

    @Test
    fun `fills shortcuts with recent conversations when nothing is unread`() {
        val allRead = listOf(readNewest, readMiddle)

        assertEquals(listOf(readNewest, readMiddle), selectShortcutConversations(allRead, limit = 3))
    }

    @Test
    fun `returns empty list for non-positive limit`() {
        assertEquals(emptyList<ConversationSummary>(), selectShortcutConversations(conversations, limit = 0))
    }
}
