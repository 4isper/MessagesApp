package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeCustomizationStore
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSimChoiceStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PruneOrphanChatDataUseCaseTest {
    private class FakeTrash : TrashRepository {
        val entries = MutableStateFlow<List<TrashEntry>>(emptyList())

        override fun observeEntries(): Flow<List<TrashEntry>> = entries

        override suspend fun save(
            title: String,
            messages: List<BackupMessage>,
            deletedAtMillis: Long,
            sourceThreadId: Long?,
        ): String = "id"

        override suspend fun restore(id: String): Boolean = true

        override suspend fun remove(id: String) = Unit

        override suspend fun removeAll() = Unit

        override suspend fun prune(nowMillis: Long) = Unit
    }

    private val conversations = FakeConversationRepository()
    private val flags = FakeFlagsStore()
    private val customizations = FakeCustomizationStore()
    private val drafts = FakeDraftStore()
    private val simChoices = FakeSimChoiceStore()
    private val trash = FakeTrash()
    private val chatFolders = FakeChatFolderStore()

    private fun useCase(): PruneOrphanChatDataUseCase =
        PruneOrphanChatDataUseCase(
            conversations = conversations,
            flagsStore = flags,
            customizationStore = customizations,
            draftStore = drafts,
            simChoiceStore = simChoices,
            trash = trash,
            chatFolderStore = chatFolders,
        )

    private suspend fun seed() {
        flags.setPinned(1L, true)
        flags.setPinned(3L, true)
        flags.setPinned(9L, true)
        flags.setLocked(3L, true)
        flags.setSoundUri(3L, "content://media/ringtone/1")
        flags.snoozeUntil(3L, 9_000L)
        flags.setAutoReply(3L, enabled = false)
        flags.setHidePreview(3L, hidden = true)
        flags.setMuted(2L, true)
        customizations.setCustomization(2L, ConversationCustomization(title = "Живой"))
        customizations.setCustomization(3L, ConversationCustomization(title = "Удалённый"))
        customizations.setCustomization(9L, ConversationCustomization(title = "В корзине"))
        drafts.save("thread:2", "Живой")
        drafts.save("thread:3", "Удалённый")
        drafts.save("address:+79990001122", "Новому номеру")
        simChoices.setChosenSim("thread:2", 2)
        simChoices.setChosenSim("thread:3", 1)
        simChoices.setChosenSim("address:+79990001122", 1)
        runBlocking {
            chatFolders.setFolders(
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья")),
                    assignments =
                        mapOf(
                            2L to "f1",
                            3L to "f1",
                            9L to "f1",
                        ),
                ),
            )
        }
    }

    @Test
    fun `missing threads are pruned in every store while live and trashed ones are kept`() =
        runTest {
            conversations.existingThreadIds = setOf(1L, 2L)
            trash.entries.value = listOf(TrashEntry("t", "В корзине", 1_000L, 1, "Привет", sourceThreadId = 9L))
            seed()

            useCase()()

            val savedFlags = flags.state.value
            assertEquals(setOf(1L, 9L), savedFlags.pinnedThreadIds)
            assertEquals(setOf(2L), savedFlags.mutedThreadIds)
            assertTrue(savedFlags.lockedThreadIds.isEmpty())
            assertTrue(savedFlags.soundUris.isEmpty())
            assertTrue(savedFlags.snoozedUntilMillis.isEmpty())
            assertTrue(savedFlags.autoReplyOffThreadIds.isEmpty())
            assertTrue(savedFlags.hidePreviewThreadIds.isEmpty())
            assertEquals(setOf(2L, 9L), customizations.state.value.keys)
            assertEquals(setOf("thread:2", "address:+79990001122"), drafts.drafts.value.keys)
            assertEquals(setOf("thread:2", "address:+79990001122"), simChoices.choices.keys)
            assertEquals(mapOf(2L to "f1", 9L to "f1"), chatFolders.state.value.assignments)
        }

    @Test
    fun `nothing is removed when the conversations provider fails`() =
        runTest {
            conversations.existingThreadIdsError = SecurityException("no permission")
            seed()

            val result = runCatching { useCase()() }

            assertTrue(result.isFailure)
            assertTrue(flags.state.value.isPinned(3L))
            assertTrue(flags.state.value.isLocked(3L))
            assertTrue(flags.state.value.hidesPreview(3L))
            assertTrue(customizations.state.value.containsKey(3L))
            assertEquals("Удалённый", drafts.drafts.value["thread:3"])
            assertEquals(1, simChoices.choices["thread:3"])
            assertEquals(setOf(2L, 3L, 9L), chatFolders.state.value.assignments.keys)
        }

    @Test
    fun `without a trash repository threads missing from the provider are pruned`() =
        runTest {
            conversations.existingThreadIds = setOf(2L)
            seed()
            val prune =
                PruneOrphanChatDataUseCase(
                    conversations = conversations,
                    flagsStore = flags,
                    customizationStore = customizations,
                    draftStore = drafts,
                    simChoiceStore = simChoices,
                )

            prune()

            assertFalse(flags.state.value.isPinned(9L))
            assertFalse(customizations.state.value.containsKey(9L))
        }
}
