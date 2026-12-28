package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.model.Trash
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TrashTest {
    private val now = 1_800_000_000_000L

    private class FakeTrash : TrashRepository {
        val entries = MutableStateFlow<List<TrashEntry>>(emptyList())
        val saved = mutableListOf<Triple<String, List<BackupMessage>, Long>>()
        val removed = mutableListOf<String>()
        val pruned = mutableListOf<Long>()
        var nextId: String? = "trash-1"

        override fun observeEntries(): Flow<List<TrashEntry>> = entries

        val savedSources = mutableListOf<Long?>()

        override suspend fun save(
            title: String,
            messages: List<BackupMessage>,
            deletedAtMillis: Long,
            sourceThreadId: Long?,
        ): String? {
            saved += Triple(title, messages, deletedAtMillis)
            savedSources += sourceThreadId
            return nextId
        }

        override suspend fun restore(id: String): Boolean = true

        override suspend fun remove(id: String) {
            removed += id
        }

        override suspend fun removeAll() = Unit

        override suspend fun prune(nowMillis: Long) {
            pruned += nowMillis
        }
    }

    private class FakeRepository : ConversationRepository {
        val conversations = MutableStateFlow<List<ConversationSummary>>(emptyList())
        var backup: List<BackupMessage> = emptyList()
        var deleteResult = true
        val deleted = mutableListOf<Long>()

        override fun observeConversations(): Flow<List<ConversationSummary>> = conversations

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = backup

        override suspend fun loadMessagesForBackup(threadIds: Set<Long>?): List<BackupMessage> = backup

        override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult =
            ImportWriteResult(messages.size, 0, 0)

        override suspend fun deleteConversation(threadId: Long): Boolean {
            deleted += threadId
            return deleteResult
        }
    }

    private fun message(body: String) =
        BackupMessage(
            address = "+79990001122",
            body = body,
            timestampMillis = now - 1_000L,
            outgoing = false,
            read = true,
        )

    @Test
    fun `deleting a chat stores a trash copy then prunes expired entries`() =
        runTest {
            val repo = FakeRepository()
            repo.conversations.value =
                listOf(
                    ConversationSummary(
                        threadId = 7L,
                        participants = listOf(Participant(address = "+79990001122", displayName = "Анна")),
                        snippet = "Привет",
                        dateMillis = now,
                        unreadCount = 0,
                        messageCount = 2,
                    ),
                )
            repo.backup = listOf(message("Привет"), message("Пока"))
            val trash = FakeTrash()
            val useCase = DeleteConversationUseCase(repo, trash) { now }

            assertTrue(useCase(7L))

            assertEquals(listOf(7L), repo.deleted)
            val (title, messages, deletedAt) = trash.saved.single()
            assertEquals("Анна", title)
            assertEquals(repo.backup, messages)
            assertEquals(now, deletedAt)
            assertEquals(listOf(7L), trash.savedSources)
            assertEquals(listOf(now), trash.pruned)
            assertTrue(trash.removed.isEmpty())
        }

    @Test
    fun `failed provider delete rolls back the trash copy`() =
        runTest {
            val repo =
                FakeRepository().apply {
                    deleteResult = false
                    backup = listOf(message("Привет"))
                }
            val trash = FakeTrash()
            val useCase = DeleteConversationUseCase(repo, trash) { now }

            assertFalse(useCase(7L))

            assertEquals(listOf("trash-1"), trash.removed)
            assertTrue(trash.pruned.isEmpty())
        }

    @Test
    fun `empty chat is deleted without a trash entry and retention is thirty days`() =
        runTest {
            val repo = FakeRepository()
            val trash = FakeTrash()
            val useCase = DeleteConversationUseCase(repo, trash) { now }

            assertTrue(useCase(9L))
            assertTrue(trash.saved.isEmpty())

            assertEquals(30, Trash.RETENTION_DAYS)
            assertFalse(Trash.isExpired(now - Trash.RETENTION_MILLIS + 1L, now))
            assertTrue(Trash.isExpired(now - Trash.RETENTION_MILLIS, now))
        }
}
