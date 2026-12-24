package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.StarredStore
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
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

        val extended = parseSearchQuery("папка:Семья избранные есть:фото", zone)
        assertEquals("Семья", extended.folder)
        assertTrue(extended.isStarred)
        assertTrue(extended.hasPhoto)
        assertFalse(extended.isEmpty)

        val extendedEn = parseSearchQuery("folder:Work is:starred has:photo", zone)
        assertEquals("Work", extendedEn.folder)
        assertTrue(extendedEn.isStarred)
        assertTrue(extendedEn.hasPhoto)
        val emptyFolder = parseSearchQuery("папка:", zone)
        assertEquals("папка:", emptyFolder.text)
        assertTrue(emptyFolder.folder == null)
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

        val folders =
            ChatFolders(
                folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")),
                assignments = mapOf(2L to "f1"),
            )
        assertEquals(listOf(family), filterConversations(all, "папка:Семья", folders))
        assertEquals(listOf(family), filterConversations(all, "folder:семья", folders))
        assertEquals(emptyList<ConversationSummary>(), filterConversations(all, "папка:Работа", folders))
        assertEquals(emptyList<ConversationSummary>(), filterConversations(all, "папка:Нет", folders))
        assertEquals(listOf(anna), filterConversations(all, "избранные", folders, starredThreadIds = setOf(1L)))
        assertEquals(
            listOf(family),
            filterConversations(all, "is:starred папка:Семья", folders, starredThreadIds = setOf(2L)),
        )
        assertEquals(emptyList<ConversationSummary>(), filterConversations(all, "есть:вложение"))
        assertEquals(emptyList<ConversationSummary>(), filterConversations(all, "есть:фото"))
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

        var keyedHits: List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> =
            keyedHits.filter { hit -> hit.messageKey in keys }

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
            val photo =
                SearchMessageHit(
                    3L,
                    "mms-3",
                    "+79990004455",
                    "Снимок",
                    day(2026, 12, 22),
                    isMms = true,
                    hasAttachment = true,
                    hasPhoto = true,
                )
            repo.hits = listOf(sms, mms, photo)
            val starred = FakeStarredStore(setOf("sms-1"))
            val search = SearchMessagesUseCase(repo, starred)

            assertEquals(listOf(mms, photo), search("есть:вложение"))
            assertEquals(listOf(photo), search("есть:фото"))
            assertEquals(listOf(photo), search("has:photo"))
            assertEquals("", repo.lastQuery)
            assertEquals(listOf(mms), search("непрочитанные"))
            assertEquals(listOf(mms), search("от:+79990003344"))
            assertEquals("+79990003344", repo.lastQuery)
            assertEquals(listOf(mms, photo), search("после:2026-12-21"))
            assertEquals(listOf(sms), search("до:2026-12-20"))
            assertEquals(listOf(sms), search("привет"))
            assertEquals("привет", repo.lastQuery)
            assertTrue(search("   ").isEmpty())

            repo.keyedHits = listOf(sms, mms)
            assertEquals(listOf(sms), search("избранные"))
            assertEquals(listOf(sms), search("is:starred"))
            assertEquals(listOf(sms), search("избранные привет"))
            starred.keys.clear()
            assertTrue(search("избранные").isEmpty())
        }

    private class FakeStarredStore(
        initial: Set<String> = emptySet(),
    ) : StarredStore {
        val keys = initial.toMutableSet()

        override fun observeStarredKeys(): Flow<Set<String>> = flowOf(keys)

        override suspend fun setStarred(
            key: String,
            starred: Boolean,
        ) {
            if (starred) keys += key else keys -= key
        }
    }
}
