package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.conversations.applyConversationFilter
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ConversationFilterTest {
    private val unreadContact =
        ConversationSummary(
            threadId = 1L,
            participants = listOf(Participant(address = "+79990001122", displayName = "Анна", contactId = 5L)),
            snippet = "Привет",
            dateMillis = 3_000L,
            unreadCount = 1,
            messageCount = 2,
        )
    private val otpUnknown =
        ConversationSummary(
            threadId = 2L,
            participants = listOf(Participant(address = "+79995550000")),
            snippet = "Код подтверждения 4321",
            dateMillis = 2_000L,
            unreadCount = 0,
            messageCount = 1,
        )
    private val readContact =
        ConversationSummary(
            threadId = 3L,
            participants = listOf(Participant(address = "+79990003344", displayName = "Борис", contactId = 6L)),
            snippet = "Созвонимся позже",
            dateMillis = 1_000L,
            unreadCount = 0,
            messageCount = 4,
        )
    private val conversations = listOf(unreadContact, otpUnknown, readContact)

    @Test
    fun `all filter keeps every conversation in order`() {
        assertEquals(conversations, applyConversationFilter(conversations, ConversationFilter.ALL))
    }

    @Test
    fun `unread filter keeps only conversations with unread messages`() {
        assertEquals(listOf(unreadContact), applyConversationFilter(conversations, ConversationFilter.UNREAD))
    }

    @Test
    fun `contacts filter keeps conversations with a known contact`() {
        assertEquals(
            listOf(unreadContact, readContact),
            applyConversationFilter(conversations, ConversationFilter.CONTACTS),
        )
    }

    @Test
    fun `codes filter keeps conversations whose snippet contains an otp code`() {
        assertEquals(listOf(otpUnknown), applyConversationFilter(conversations, ConversationFilter.OTP))
    }
}
