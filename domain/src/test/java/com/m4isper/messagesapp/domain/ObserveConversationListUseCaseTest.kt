package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ObserveConversationListUseCaseTest {
    private class FakeConversationRepository(
        private val conversations: List<ConversationSummary>,
    ) : ConversationRepository {
        override fun observeConversations(): Flow<List<ConversationSummary>> = MutableStateFlow(conversations)

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    private class FakeArchiveStore : ArchiveStore {
        val archived = MutableStateFlow<Set<Long>>(emptySet())

        override fun observeArchivedThreadIds(): Flow<Set<Long>> = archived

        override suspend fun setArchived(
            threadId: Long,
            archived: Boolean,
        ) {
            this.archived.value = if (archived) this.archived.value + threadId else this.archived.value - threadId
        }
    }

    private class FakeBlockStore : BlockStore {
        val blocked = MutableStateFlow<Set<String>>(emptySet())

        override fun observeBlockedAddresses(): Flow<Set<String>> = blocked

        override suspend fun block(address: String) {
            blocked.value = blocked.value + address
        }

        override suspend fun unblock(address: String) {
            blocked.value = blocked.value - address
        }

        override suspend fun isBlocked(address: String): Boolean = address in blocked.value
    }

    private val anna = conversation(1L, "+79990001122")
    private val unknown = conversation(2L, "+79995550000")

    private fun conversation(
        threadId: Long,
        address: String,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = address)),
        snippet = "",
        dateMillis = 0L,
        unreadCount = 0,
        messageCount = 1,
    )

    @Test
    fun `list regroups when a conversation is archived and blocked`() =
        runTest {
            val archiveStore = FakeArchiveStore()
            val blockStore = FakeBlockStore()
            val useCase =
                ObserveConversationListUseCase(
                    conversations = FakeConversationRepository(listOf(anna, unknown)),
                    archiveStore = archiveStore,
                    blockStore = blockStore,
                )

            assertEquals(listOf(anna, unknown), useCase().first().active)

            SetConversationArchivedUseCase(archiveStore)(threadId = 1L, archived = true)
            val archived = useCase().first()
            assertEquals(listOf(anna), archived.archived)
            assertEquals(listOf(unknown), archived.active)

            blockStore.block("+7 999 555-00-00")
            val blocked = useCase().first()
            assertEquals(listOf(unknown), blocked.blocked)
            assertEquals(listOf(anna), blocked.archived)
        }
}
