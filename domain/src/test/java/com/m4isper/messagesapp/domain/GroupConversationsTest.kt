package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.conversations.isConversationBlocked
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupConversationsTest {
    private val anna =
        conversation(threadId = 1L, address = "+79990001122", name = "Анна Соколова")
    private val unknown = conversation(threadId = 2L, address = "+7 999 555-35-35")
    private val group =
        conversation(
            threadId = 3L,
            addresses = listOf("+79990000001", "+79990000002"),
        )
    private val blocked = conversation(threadId = 4L, address = "+79995550000")
    private val all = listOf(anna, unknown, group, blocked)

    private fun conversation(
        threadId: Long,
        address: String = "",
        addresses: List<String> = emptyList(),
        name: String? = null,
    ) = ConversationSummary(
        threadId = threadId,
        participants =
            (addresses.ifEmpty { listOf(address) }).map { Participant(address = it, displayName = name) },
        snippet = "Привет",
        dateMillis = threadId * 1_000L,
        unreadCount = 0,
        messageCount = 1,
    )

    @Test
    fun `without archive and block every conversation is active`() {
        val result = groupConversations(all, archivedThreadIds = emptySet(), blockedAddresses = emptySet())
        assertEquals(ConversationList(active = all), result)
    }

    @Test
    fun `archived conversations are hidden from active`() {
        val result = groupConversations(all, archivedThreadIds = setOf(1L, 2L), blockedAddresses = emptySet())
        assertEquals(listOf(anna, unknown), result.archived)
        assertEquals(listOf(group, blocked), result.active)
    }

    @Test
    fun `blocked number matches another formatting of the same number`() {
        val result = groupConversations(all, archivedThreadIds = emptySet(), blockedAddresses = setOf("89995550000"))
        assertEquals(listOf(blocked), result.blocked)
        assertFalse(result.active.contains(blocked))
    }

    @Test
    fun `block wins over archive`() {
        val result = groupConversations(all, archivedThreadIds = setOf(4L), blockedAddresses = setOf("+79995550000"))
        assertEquals(listOf(blocked), result.blocked)
        assertTrue(result.archived.isEmpty())
    }

    @Test
    fun `group is blocked when at least one participant is blocked`() {
        assertTrue(isConversationBlocked(group, setOf("+7 999 000-00-02")))
        assertFalse(isConversationBlocked(group, setOf("+79990000003")))
    }
}
