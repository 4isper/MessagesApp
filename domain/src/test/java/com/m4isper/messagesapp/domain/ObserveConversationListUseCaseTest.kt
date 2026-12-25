package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ObserveConversationListUseCaseTest {
    private class FakeSpamStore : SpamStore {
        val rules = MutableStateFlow(SpamRules())
        val spamAddresses = MutableStateFlow<Set<String>>(emptySet())

        override fun observeSpamRules(): Flow<SpamRules> = rules

        override fun observeSpamAddresses(): Flow<Set<String>> = spamAddresses

        override suspend fun setSpamRules(rules: SpamRules) {
            this.rules.value = rules
        }

        override suspend fun setSpam(
            address: String,
            spam: Boolean,
        ) {
            spamAddresses.value = if (spam) spamAddresses.value + address else spamAddresses.value - address
        }

        override suspend fun isSpam(address: String): Boolean = address in spamAddresses.value
    }

    private class FakeConversationRepository(
        private val conversations: List<ConversationSummary>,
    ) : ConversationRepository {
        override fun observeConversations(): Flow<List<ConversationSummary>> = MutableStateFlow(conversations)

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = emptyList()

        override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult =
            ImportWriteResult(imported = messages.size, duplicates = 0, failed = 0)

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

        override fun observeBlockedKeywords(): Flow<Set<String>> = MutableStateFlow(emptySet())

        override suspend fun setBlockedKeywords(keywords: Set<String>) = Unit

        override suspend fun isKeywordBlocked(body: String): Boolean = false
    }

    private class FakeFlagsStore : ConversationFlagsStore {
        val flags = MutableStateFlow(ConversationFlags())

        override fun observeFlags(): Flow<ConversationFlags> = flags

        override suspend fun setPinned(
            threadId: Long,
            pinned: Boolean,
        ) {
            val current = flags.value
            flags.value =
                current.copy(
                    pinnedThreadIds =
                        if (pinned) {
                            current.pinnedThreadIds + threadId
                        } else {
                            current.pinnedThreadIds -
                                threadId
                        },
                )
        }

        override suspend fun setMuted(
            threadId: Long,
            muted: Boolean,
        ) {
            val current = flags.value
            val next = if (muted) current.mutedThreadIds + threadId else current.mutedThreadIds - threadId
            flags.value = current.copy(mutedThreadIds = next, mutedUntilMillis = current.mutedUntilMillis - threadId)
        }

        override suspend fun muteUntil(
            threadId: Long,
            untilMillis: Long,
        ) {
            val current = flags.value
            flags.value =
                current.copy(
                    mutedThreadIds = current.mutedThreadIds - threadId,
                    mutedUntilMillis = current.mutedUntilMillis + (threadId to untilMillis),
                )
        }

        override suspend fun setSoundUri(
            threadId: Long,
            uri: String?,
        ) = Unit

        override suspend fun setVibration(
            threadId: Long,
            enabled: Boolean,
        ) = Unit

        override suspend fun setLocked(
            threadId: Long,
            locked: Boolean,
        ) {
            val current = flags.value
            val next = if (locked) current.lockedThreadIds + threadId else current.lockedThreadIds - threadId
            flags.value = current.copy(lockedThreadIds = next)
        }

        override suspend fun clearLocked() {
            flags.value = flags.value.copy(lockedThreadIds = emptySet())
        }

        override suspend fun snoozeUntil(
            threadId: Long,
            untilMillis: Long,
        ) {
            flags.value =
                flags.value.copy(snoozedUntilMillis = flags.value.snoozedUntilMillis + (threadId to untilMillis))
        }

        override suspend fun clearSnooze(threadId: Long) {
            flags.value = flags.value.copy(snoozedUntilMillis = flags.value.snoozedUntilMillis - threadId)
        }

        override suspend fun setAutoReply(
            threadId: Long,
            enabled: Boolean,
        ) = Unit

        override suspend fun setHidePreview(
            threadId: Long,
            hidden: Boolean,
        ) = Unit

        override suspend fun setAutoReplyText(
            threadId: Long,
            text: String?,
        ) = Unit

        override suspend fun prune(existingThreadIds: Set<Long>) = Unit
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
                    flagsStore = FakeFlagsStore(),
                    spamStore = FakeSpamStore(),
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

    @Test
    fun `pinned conversation goes first and muted flag reaches the row`() =
        runTest {
            val flagsStore = FakeFlagsStore()
            val useCase =
                ObserveConversationListUseCase(
                    conversations = FakeConversationRepository(listOf(anna, unknown)),
                    archiveStore = FakeArchiveStore(),
                    blockStore = FakeBlockStore(),
                    flagsStore = flagsStore,
                    spamStore = FakeSpamStore(),
                )

            flagsStore.setPinned(threadId = 2L, pinned = true)
            flagsStore.setMuted(threadId = 1L, muted = true)

            val active = useCase().first().active
            assertEquals(listOf(2L, 1L), active.map { it.threadId })
            assertEquals(true, active.first().pinned)
            assertEquals(true, active.last().muted)
        }
}
