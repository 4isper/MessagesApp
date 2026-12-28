package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.conversations.unreadCountsByFilter
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FilterConversationsTest {
    private val anna =
        ConversationSummary(
            threadId = 1L,
            participants = listOf(Participant(address = "+79990001122", displayName = "Анна Соколова")),
            snippet = "Увидимся завтра в 10",
            dateMillis = 2_000L,
            unreadCount = 2,
            messageCount = 5,
        )
    private val unknown =
        ConversationSummary(
            threadId = 2L,
            participants = listOf(Participant(address = "+7 999 555-35-35")),
            snippet = "Код подтверждения 4321",
            dateMillis = 1_000L,
            unreadCount = 0,
            messageCount = 1,
        )
    private val group =
        ConversationSummary(
            threadId = 3L,
            participants =
                listOf(
                    Participant(address = "+79990000001", displayName = "Иван"),
                    Participant(address = "+79990000002", displayName = "Мария"),
                ),
            snippet = "Собираемся в субботу",
            dateMillis = 3_000L,
            unreadCount = 0,
            messageCount = 12,
        )
    private val conversations = listOf(group, anna, unknown)

    @Test
    fun `blank query returns the same list`() {
        assertEquals(conversations, filterConversations(conversations, "   "))
    }

    @Test
    fun `matches contact name case insensitively`() {
        assertEquals(listOf(anna), filterConversations(conversations, "анна"))
    }

    @Test
    fun `matches raw number even with formatting`() {
        assertEquals(listOf(unknown), filterConversations(conversations, "555-35-35"))
    }

    @Test
    fun `matches message snippet`() {
        assertEquals(listOf(anna), filterConversations(conversations, "завтра"))
    }

    @Test
    fun `matches any group participant`() {
        assertEquals(listOf(group), filterConversations(conversations, "мария"))
    }

    @Test
    fun `returns empty list when nothing matches`() {
        assertEquals(emptyList<ConversationSummary>(), filterConversations(conversations, "нет такого"))
    }

    @Test
    fun `unread counts show unread chats per filter except the unread filter itself`() {
        val contactUnread =
            ConversationSummary(
                threadId = 10L,
                participants = listOf(Participant("+79990001122", contactId = 1L, displayName = "Анна")),
                snippet = "Привет",
                dateMillis = 1_000L,
                unreadCount = 2,
                messageCount = 1,
            )
        val serviceUnread =
            ConversationSummary(
                threadId = 11L,
                participants = listOf(Participant("900")),
                snippet = "Код подтверждения 1234",
                dateMillis = 2_000L,
                unreadCount = 1,
                messageCount = 1,
            )
        val transactionUnread =
            ConversationSummary(
                threadId = 12L,
                participants = listOf(Participant("+79990005555")),
                snippet = "Покупка 540 ₽",
                dateMillis = 3_000L,
                unreadCount = 3,
                messageCount = 1,
            )
        val readContact =
            ConversationSummary(
                threadId = 13L,
                participants = listOf(Participant("+79990006666", contactId = 2L, displayName = "Борис")),
                snippet = "Привет",
                dateMillis = 4_000L,
                unreadCount = 0,
                messageCount = 1,
            )
        val list = listOf(contactUnread, serviceUnread, transactionUnread, readContact)

        assertEquals(
            mapOf(
                ConversationFilter.ALL to 3,
                ConversationFilter.CONTACTS to 1,
                ConversationFilter.SERVICES to 1,
                ConversationFilter.TRANSACTIONS to 1,
            ),
            unreadCountsByFilter(list),
        )
        assertEquals(emptyMap<ConversationFilter, Int>(), unreadCountsByFilter(listOf(readContact)))
    }
}
