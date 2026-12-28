package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUntilUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TimedMuteTest {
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
        ) {
            val current = state.value
            state.value =
                current.copy(
                    mutedThreadIds =
                        if (muted) current.mutedThreadIds + threadId else current.mutedThreadIds - threadId,
                    mutedUntilMillis = current.mutedUntilMillis - threadId,
                )
        }

        override suspend fun muteUntil(
            threadId: Long,
            untilMillis: Long,
        ) {
            val current = state.value
            state.value =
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
        ) = Unit

        override suspend fun clearLocked() = Unit

        override suspend fun snoozeUntil(
            threadId: Long,
            untilMillis: Long,
        ) = Unit

        override suspend fun clearSnooze(threadId: Long) = Unit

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

    @Test
    fun `timed mute keeps the chat muted only until the deadline`() {
        val now = 1_000_000L
        val flags = ConversationFlags(mutedUntilMillis = mapOf(7L to now + 5_000L))

        assertTrue(flags.isMuted(7L, now))
        assertTrue(flags.isMuted(7L, now + 4_999L))
        assertFalse(flags.isMuted(7L, now + 5_000L))
        assertFalse(flags.isMuted(8L, now))
    }

    @Test
    fun `permanent mute wins regardless of the clock`() {
        val flags = ConversationFlags(mutedThreadIds = setOf(7L))
        assertTrue(flags.isMuted(7L, nowMillis = Long.MAX_VALUE / 2))
    }

    @Test
    fun `use case stores the deadline and replaces a permanent mute`() =
        runTest {
            val store = FakeFlagsStore()
            val until = 2_000_000L
            store.setMuted(7L, muted = true)

            SetConversationMutedUntilUseCase(store)(7L, until)

            val flags = store.state.value
            assertTrue(flags.isMuted(7L, nowMillis = until - 1L))
            assertFalse(flags.isMuted(7L, nowMillis = until))
            assertEquals(mapOf(7L to until), flags.mutedUntilMillis)
            assertTrue(flags.mutedThreadIds.isEmpty())
        }
}
