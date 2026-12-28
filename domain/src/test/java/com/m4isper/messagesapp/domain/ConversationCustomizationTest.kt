package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.groupConversations
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.usecase.SetConversationCustomizationUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConversationCustomizationTest {
    private class FakeStore : ConversationCustomizationStore {
        val state = MutableStateFlow<Map<Long, ConversationCustomization>>(emptyMap())

        override fun observeCustomizations(): Flow<Map<Long, ConversationCustomization>> = state

        override suspend fun setCustomization(
            threadId: Long,
            customization: ConversationCustomization,
        ) {
            state.value =
                if (customization.isEmpty) {
                    state.value - threadId
                } else {
                    state.value + (threadId to customization)
                }
        }

        override suspend fun prune(existingThreadIds: Set<Long>) {
            state.value = state.value.filterKeys { it in existingThreadIds }
        }
    }

    private fun conversation(threadId: Long = 7L) =
        ConversationSummary(
            threadId = threadId,
            participants = listOf(Participant(address = "+79990001122"), Participant(address = "+79990003344")),
            snippet = "Привет",
            dateMillis = 1_000L,
            unreadCount = 0,
            messageCount = 2,
        )

    @Test
    fun `grouping applies local name note and color on top of provider data`() {
        val result =
            groupConversations(
                conversations = listOf(conversation()),
                archivedThreadIds = emptySet(),
                blockedAddresses = emptySet(),
                flags = ConversationFlags(),
                customizations = mapOf(7L to ConversationCustomization("Семья", "Позвонить маме", 3)),
            )
        val chat = result.active.single()
        assertEquals("Семья", chat.title)
        assertEquals("Позвонить маме", chat.customNote)
        assertEquals(3, chat.customColor)

        val plain = conversation(threadId = 8L)
        assertTrue(plain.title.contains("+79990001122"))
        assertTrue(plain.customNote.isEmpty())
        assertNull(plain.customColor)
    }

    @Test
    fun `use case trims text clamps color and clears empty customization`() =
        runTest {
            val store = FakeStore()
            val set = SetConversationCustomizationUseCase(store)

            set(7L, ConversationCustomization("  Семья  ", "  заметка  ", colorIndex = 12))
            val saved = store.state.value.getValue(7L)
            assertEquals("Семья", saved.title)
            assertEquals("заметка", saved.note)
            assertNull(saved.colorIndex)

            set(7L, ConversationCustomization("", "", null))
            assertTrue(store.state.value.isEmpty())
        }
}
