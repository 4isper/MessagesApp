package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.StarredStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StarredUseCasesTest {
    private class FakeStarredStore : StarredStore {
        val keys = MutableStateFlow<Set<String>>(emptySet())

        override fun observeStarredKeys(): Flow<Set<String>> = keys

        override suspend fun setStarred(
            key: String,
            starred: Boolean,
        ) {
            keys.value = if (starred) keys.value + key else keys.value - key
        }
    }

    private class FakeRepository : ConversationRepository {
        var messages: Map<String, SearchMessageHit> = emptyMap()
        var loadCalls = 0

        override fun observeConversations(): Flow<List<ConversationSummary>> = MutableStateFlow(emptyList())

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> {
            loadCalls += 1
            return keys.mapNotNull(messages::get).sortedByDescending { it.timestampMillis }
        }

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = emptyList()

        override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult =
            ImportWriteResult(imported = 0, duplicates = 0, failed = 0)

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    private fun hit(
        key: String,
        time: Long,
    ): SearchMessageHit =
        SearchMessageHit(
            threadId = 1L,
            messageKey = key,
            address = "+79990001122",
            body = "text $key",
            timestampMillis = time,
        )

    @Test
    fun `set starred trims keys ignores blanks and toggles the store`() =
        runTest {
            val store = FakeStarredStore()
            val setStarred = SetMessageStarredUseCase(store)

            setStarred("  sms-1 ", true)
            setStarred("   ", true)
            setStarred("mms-2", true)
            assertEquals(setOf("sms-1", "mms-2"), store.keys.value)

            setStarred("sms-1", false)
            assertEquals(setOf("mms-2"), store.keys.value)
        }

    @Test
    fun `observe starred messages loads only starred keys newest first`() =
        runTest {
            val store = FakeStarredStore()
            val repository =
                FakeRepository().apply {
                    messages =
                        mapOf(
                            "sms-1" to hit("sms-1", 10L),
                            "mms-2" to hit("mms-2", 20L),
                            "sms-3" to hit("sms-3", 30L),
                        )
                }
            store.keys.value = setOf("sms-1", "mms-2")
            val observe = ObserveStarredMessagesUseCase(store, repository)

            val hits = observe().first()

            assertEquals(listOf("mms-2", "sms-1"), hits.map { it.messageKey })
            assertEquals(1, repository.loadCalls)
        }

    @Test
    fun `observe starred messages skips the repository when nothing is starred`() =
        runTest {
            val store = FakeStarredStore()
            val repository = FakeRepository()
            val observe = ObserveStarredMessagesUseCase(store, repository)

            assertTrue(observe().first().isEmpty())
            assertEquals(0, repository.loadCalls)
        }
}
