package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.conversations.applyConversationFilter
import com.m4isper.messagesapp.domain.conversations.looksLikeServiceAddress
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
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

    private val shortCode = conversation(4L, "900", "Баланс 1 250 ₽. Покупка 540 ₽", contactId = null)
    private val alphanumericSender = conversation(5L, "OZON", "Заказ 123 доставлен", contactId = null)
    private val personalNumber = conversation(6L, "+79990004455", "Привет, как дела?", contactId = null)
    private val transactionFromContact =
        conversation(7L, "+79990005566", "Перевод 500 ₽ получен. Баланс 2000 ₽", contactId = 9L)
    private val groupWithShortNumber =
        ConversationSummary(
            threadId = 8L,
            participants = listOf(Participant(address = "900"), Participant(address = "+79990006677")),
            snippet = "Привет",
            dateMillis = 500L,
            unreadCount = 0,
            messageCount = 1,
        )

    private fun conversation(
        threadId: Long,
        address: String,
        snippet: String,
        contactId: Long?,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = address, contactId = contactId)),
        snippet = snippet,
        dateMillis = threadId * 100L,
        unreadCount = 0,
        messageCount = 1,
    )

    @Test
    fun `services filter keeps codes, short codes and alphanumeric senders but not personal numbers`() {
        val list =
            listOf(
                otpUnknown,
                shortCode,
                alphanumericSender,
                personalNumber,
                transactionFromContact,
                groupWithShortNumber,
            )
        assertEquals(
            listOf(otpUnknown, shortCode, alphanumericSender),
            applyConversationFilter(list, ConversationFilter.SERVICES),
        )
    }

    @Test
    fun `transactions filter keeps messages with payment words`() {
        val list = listOf(unreadContact, shortCode, alphanumericSender, personalNumber, transactionFromContact)
        assertEquals(
            listOf(shortCode, transactionFromContact),
            applyConversationFilter(list, ConversationFilter.TRANSACTIONS),
        )
    }

    @Test
    fun `service address heuristic accepts short codes and sender names, rejects phones and mail`() {
        assertTrue(looksLikeServiceAddress("900"))
        assertTrue(looksLikeServiceAddress("Sberbank"))
        assertTrue(looksLikeServiceAddress("1234"))
        assertFalse(looksLikeServiceAddress("+79990001122"))
        assertFalse(looksLikeServiceAddress("79990001122"))
        assertFalse(looksLikeServiceAddress("8 800 555-35-35"))
        assertFalse(looksLikeServiceAddress("user@bank.ru"))
        assertFalse(looksLikeServiceAddress("12"))
        assertFalse(looksLikeServiceAddress(""))
    }
}
