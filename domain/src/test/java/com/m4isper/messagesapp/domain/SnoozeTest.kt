package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SnoozeTest {
    private class FakeFlagsStore : ConversationFlagsStore {
        val state = MutableStateFlow(ConversationFlags())

        override fun observeFlags(): Flow<ConversationFlags> = state

        override suspend fun setPinned(
            threadId: Long,
            pinned: Boolean,
        ) = Unit

        override suspend fun setMuted(
            threadId: Long,
            muted: Boolean,
        ) = Unit

        override suspend fun muteUntil(
            threadId: Long,
            untilMillis: Long,
        ) = Unit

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
        ) = Unit

        override suspend fun clearLocked() = Unit

        override suspend fun snoozeUntil(
            threadId: Long,
            untilMillis: Long,
        ) {
            state.value =
                state.value.copy(snoozedUntilMillis = state.value.snoozedUntilMillis + (threadId to untilMillis))
        }

        override suspend fun clearSnooze(threadId: Long) {
            state.value = state.value.copy(snoozedUntilMillis = state.value.snoozedUntilMillis - threadId)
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

    private fun conversation(
        threadId: Long,
        address: String,
        unreadCount: Int = 0,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = address)),
        snippet = "Привет",
        dateMillis = threadId * 1_000L,
        unreadCount = unreadCount,
        messageCount = 1,
    )

    @Test
    fun `snoozed conversation is hidden until its deadline and returns with the unread badge`() {
        val chat = conversation(7L, "+79990001122", unreadCount = 3)
        val now = 1_000_000L
        val until = now + 60_000L
        val flags = ConversationFlags(snoozedUntilMillis = mapOf(7L to until))

        val hidden = groupConversations(listOf(chat), emptySet(), emptySet(), flags, nowMillis = now)
        assertTrue(hidden.active.isEmpty())
        assertEquals(listOf(chat), hidden.snoozed)

        val returned = groupConversations(listOf(chat), emptySet(), emptySet(), flags, nowMillis = until)
        assertTrue(returned.snoozed.isEmpty())
        assertEquals(listOf(chat), returned.active)
        assertEquals(3, returned.active.single().unreadCount)
    }

    @Test
    fun `snooze hides a chat from archive, spam and blocked while keeping lock on top`() {
        val chat = conversation(7L, "+79990001122")
        val locked = conversation(8L, "+79990002233")
        val flags =
            ConversationFlags(
                snoozedUntilMillis = mapOf(7L to 9_000_000L, 8L to 9_000_000L),
                lockedThreadIds = setOf(8L),
            )
        val result =
            groupConversations(
                conversations = listOf(chat, locked),
                archivedThreadIds = setOf(7L),
                blockedAddresses = setOf("+79990001122"),
                flags = flags,
                spamAddresses = setOf("+79990001122"),
                nowMillis = 1_000L,
            )

        assertEquals(listOf(chat), result.snoozed)
        assertEquals(listOf(locked), result.locked)
        assertTrue(result.active.isEmpty())
        assertTrue(result.archived.isEmpty())
        assertTrue(result.blocked.isEmpty())
        assertTrue(result.spam.isEmpty())
    }

    @Test
    fun `snooze use cases store the deadline and clear it`() =
        runTest {
            val store = FakeFlagsStore()
            val until = 2_000_000L

            SetConversationSnoozedUntilUseCase(store)(7L, until)

            assertTrue(store.state.value.isSnoozed(7L, nowMillis = 1_999_999L))
            assertFalse(store.state.value.isSnoozed(7L, nowMillis = 2_000_000L))
            assertFalse(store.state.value.isSnoozed(8L, nowMillis = 1_000L))

            ClearConversationSnoozeUseCase(store)(7L)
            assertFalse(store.state.value.isSnoozed(7L, nowMillis = 1_000L))
            assertTrue(
                store.state.value.snoozedUntilMillis
                    .isEmpty(),
            )
        }
}
