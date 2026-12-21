package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.conversations.hasSpamKeyword
import com.m4isper.messagesapp.domain.conversations.isSpamMessage
import com.m4isper.messagesapp.domain.conversations.matchesSpamPattern
import com.m4isper.messagesapp.domain.conversations.matchesSpamPatterns
import com.m4isper.messagesapp.domain.conversations.normalizeSpamPattern
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.usecase.IsSpamMessageUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpamFilterTest {
    private class FakeSpamStore(
        initialRules: SpamRules = SpamRules(),
    ) : SpamStore {
        val rules = MutableStateFlow(initialRules)
        val addresses = MutableStateFlow<Set<String>>(emptySet())

        override fun observeSpamRules(): Flow<SpamRules> = rules

        override fun observeSpamAddresses(): Flow<Set<String>> = addresses

        override suspend fun setSpamRules(rules: SpamRules) {
            this.rules.value = rules
        }

        override suspend fun setSpam(
            address: String,
            spam: Boolean,
        ) {
            val key = address.filter { it.isDigit() }
            addresses.value = if (spam) addresses.value + key else addresses.value - key
        }

        override suspend fun isSpam(address: String): Boolean = address.filter { it.isDigit() } in addresses.value
    }

    @Test
    fun `exact numeric mask matches only that number in any formatting`() {
        assertTrue(matchesSpamPattern("900", "900"))
        assertTrue(matchesSpamPattern("9 0 0", "900"))
        assertFalse(matchesSpamPattern("+7 (900) 000-00-00", "900"))
        assertFalse(matchesSpamPattern("+79001234567", "900"))
    }

    @Test
    fun `wildcard mask matches digit prefix and any tail`() {
        assertTrue(matchesSpamPattern("+79991234567", "+7999*"))
        assertTrue(matchesSpamPattern("79991234567", "7999*"))
        assertFalse(matchesSpamPattern("+79981234567", "+7999*"))
        assertTrue(matchesSpamPattern("12345", "1*5"))
        assertTrue(matchesSpamPattern("15", "1*5"))
    }

    @Test
    fun `invalid masks are ignored`() {
        assertNull(normalizeSpamPattern("abc"))
        assertNull(normalizeSpamPattern("**"))
        assertNull(normalizeSpamPattern(""))
        assertEquals("7999*", normalizeSpamPattern("+7 (999) *"))
        assertFalse(matchesSpamPattern("900", "abc"))
        assertFalse(matchesSpamPattern("", "900"))
        assertFalse(matchesSpamPatterns("900", setOf("abc", "**")))
    }

    @Test
    fun `keywords match case insensitively inside text`() {
        assertTrue(hasSpamKeyword("Ваш КРЕДИТ одобрен", setOf("кредит")))
        assertFalse(hasSpamKeyword("Обычное сообщение", setOf("кредит")))
        assertFalse(hasSpamKeyword("", setOf("кредит")))
        assertFalse(hasSpamKeyword("текст", setOf("  ")))
    }

    @Test
    fun `unknown sender filter catches only non contacts`() {
        val rules = SpamRules(filterUnknownSenders = true)
        assertTrue(isSpamMessage("+79990001122", "Привет", isKnownContact = false, rules = rules))
        assertFalse(isSpamMessage("+79990001122", "Привет", isKnownContact = true, rules = rules))
        assertFalse(isSpamMessage("+79990001122", "Привет", isKnownContact = false, rules = SpamRules()))
    }

    @Test
    fun `use case respects manual marks and rules`() =
        runTest {
            val store = FakeSpamStore(SpamRules(keywords = setOf("выигрыш")))
            val useCase = IsSpamMessageUseCase(store)

            assertTrue(useCase("+70000000000", "Ваш выигрыш ждёт", isKnownContact = true))
            assertFalse(useCase("+70000000000", "Привет", isKnownContact = false))

            store.setSpam("+70000000000", spam = true)
            assertTrue(useCase("+7 (000) 000-00-00", "Привет", isKnownContact = true))
        }

    @Test
    fun `spam section is separate from active archive and blocked`() {
        val regular = conversation(1L, "+79991111111")
        val spam = conversation(2L, "+79992222222")
        val archivedSpam = conversation(3L, "+79993333333")
        val blockedSpam = conversation(4L, "+79994444444")

        val list =
            groupConversations(
                conversations = listOf(regular, spam, archivedSpam, blockedSpam),
                archivedThreadIds = setOf(3L),
                blockedAddresses = setOf("+79994444444"),
                spamAddresses = setOf("89992222222", "+7 999 333-33-33", "+79994444444"),
            )

        assertEquals(listOf(regular), list.active)
        assertEquals(emptyList<ConversationSummary>(), list.archived)
        assertEquals(listOf(blockedSpam), list.blocked)
        assertEquals(listOf(spam, archivedSpam), list.spam)
    }

    private fun conversation(
        threadId: Long,
        address: String,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = address)),
        snippet = "Текст",
        dateMillis = threadId * 1_000L,
        unreadCount = 0,
        messageCount = 1,
    )
}
