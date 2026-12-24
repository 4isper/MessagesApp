package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SearchQueryTest {
    private val zone = ZoneOffset.UTC

    private fun day(
        year: Int,
        month: Int,
        day: Int,
    ): Long =
        LocalDate
            .of(year, month, day)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `russian and english operators parse into one query`() {
        val parsed =
            parseSearchQuery(
                "от:+7999 есть:вложение непрочитанные после:2026-12-01 до:24.12.2026 привет",
                zone,
            )
        assertEquals("привет", parsed.text)
        assertEquals("+7999", parsed.from)
        assertTrue(parsed.hasAttachment)
        assertTrue(parsed.unreadOnly)
        assertEquals(day(2026, 12, 1), parsed.afterMillis)
        assertEquals(day(2026, 12, 25), parsed.beforeMillis)
        assertFalse(parsed.isEmpty)

        val english = parseSearchQuery("from:Анна has:attachment is:unread after:2026-01-01 before:2026-01-02", zone)
        assertEquals("Анна", english.from)
        assertTrue(english.hasAttachment)
        assertTrue(english.unreadOnly)
        assertEquals(day(2026, 1, 3), english.beforeMillis)
        assertTrue(parseSearchQuery("  ", zone).isEmpty)
    }

    @Test
    fun `conversation filter understands operators and custom title`() {
        val anna =
            ConversationSummary(
                threadId = 1L,
                participants = listOf(Participant(address = "+79990001122", displayName = "Анна")),
                snippet = "Привет",
                dateMillis = day(2026, 12, 20),
                unreadCount = 1,
                messageCount = 2,
            )
        val family =
            ConversationSummary(
                threadId = 2L,
                participants = listOf(Participant(address = "+79990003344")),
                snippet = "Как дела",
                dateMillis = day(2026, 12, 10),
                unreadCount = 0,
                messageCount = 1,
                customTitle = "Семья",
            )
        val all = listOf(anna, family)

        assertEquals(listOf(anna), filterConversations(all, "от:Анна"))
        assertEquals(listOf(anna), filterConversations(all, "непрочитанные"))
        assertEquals(listOf(family), filterConversations(all, "Семья"))
        assertEquals(listOf(anna), filterConversations(all, "после:2026-12-15"))
        assertEquals(listOf(family), filterConversations(all, "до:2026-12-15"))
        assertEquals(all, filterConversations(all, ""))
    }

    private class FakeRepo : ConversationRepository {
        var lastQuery: String? = null
        var hits: List<SearchMessageHit> = emptyList()

        override fun observeConversations(): Flow<List<ConversationSummary>> = emptyFlow()

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ): List<SearchMessageHit> {
            lastQuery = query
            return if (query.isBlank()) {
                hits
            } else {
                hits.filter { hit ->
                    hit.body.contains(query, ignoreCase = true) || hit.address.contains(query, ignoreCase = true)
                }
            }
        }

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = emptyList()

        override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult =
            ImportWriteResult(0, 0, 0)

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    @Test
    fun `message search seeds operators and filters hits by sender attachment unread and dates`() =
        runTest {
            val repo = FakeRepo()
            val sms =
                SearchMessageHit(1L, "sms-1", "+79990001122", "Привет", day(2026, 12, 20), isRead = true)
            val mms =
                SearchMessageHit(
                    2L,
                    "mms-2",
                    "+79990003344",
                    "Фото",
                    day(2026, 12, 21),
                    isMms = true,
                    isRead = false,
                    hasAttachment = true,
                )
            repo.hits = listOf(sms, mms)
            val search = SearchMessagesUseCase(repo)

            assertEquals(listOf(mms), search("есть:вложение"))
            assertEquals("", repo.lastQuery)
            assertEquals(listOf(mms), search("непрочитанные"))
            assertEquals(listOf(mms), search("от:+79990003344"))
            assertEquals("+79990003344", repo.lastQuery)
            assertEquals(listOf(mms), search("после:2026-12-21"))
            assertEquals(listOf(sms), search("до:2026-12-20"))
            assertEquals(listOf(sms), search("привет"))
            assertEquals("привет", repo.lastQuery)
            assertTrue(search("   ").isEmpty())
        }
}
