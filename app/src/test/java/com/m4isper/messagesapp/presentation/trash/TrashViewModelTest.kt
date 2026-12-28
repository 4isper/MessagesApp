package com.m4isper.messagesapp.presentation.trash

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeCustomizationStore
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSimChoiceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrashViewModelTest {
    private class FakeTrash : TrashRepository {
        val entries = MutableStateFlow<List<TrashEntry>>(emptyList())
        val pruned = mutableListOf<Long>()
        val removed = mutableListOf<String>()
        var restoreResult = true

        override fun observeEntries(): Flow<List<TrashEntry>> = entries

        override suspend fun save(
            title: String,
            messages: List<BackupMessage>,
            deletedAtMillis: Long,
            sourceThreadId: Long?,
        ): String = "id"

        override suspend fun restore(id: String): Boolean = restoreResult

        override suspend fun remove(id: String) {
            removed += id
            entries.value = entries.value.filterNot { it.id == id }
        }

        var cleared = 0

        override suspend fun removeAll() {
            cleared++
            entries.value = emptyList()
        }

        override suspend fun prune(nowMillis: Long) {
            pruned += nowMillis
        }
    }

    private val trash = FakeTrash()
    private val flags = FakeFlagsStore()
    private val customizations = FakeCustomizationStore()
    private val drafts = FakeDraftStore()
    private val simChoices = FakeSimChoiceStore()
    private val pruneUseCase =
        PruneOrphanChatDataUseCase(
            conversations = FakeConversationRepository(),
            flagsStore = flags,
            customizationStore = customizations,
            draftStore = drafts,
            simChoiceStore = simChoices,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.collectEntries(viewModel: TrashViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.entries.collect { } }
    }

    @Test
    fun `entries are exposed, pruned on start and actions delegate to the repository`() =
        runTest {
            val entry = TrashEntry("a", "Анна", 1_000L, 2, "Привет")
            trash.entries.value = listOf(entry)
            val viewModel = TrashViewModel(trash, pruneUseCase)
            collectEntries(viewModel)
            advanceUntilIdle()

            assertEquals(listOf(entry), viewModel.entries.value)
            assertEquals(1, trash.pruned.size)
            customizations.setCustomization(3L, ConversationCustomization(title = "Удалённый"))

            assertTrue(viewModel.restore("a"))
            assertTrue("restore should prune orphan chat data", customizations.state.value.isEmpty())
            trash.restoreResult = false
            assertFalse(viewModel.restore("a"))

            viewModel.remove("a")
            assertTrue(trash.entries.value.isEmpty())
            assertEquals(listOf("a"), trash.removed)

            trash.entries.value = listOf(entry)
            customizations.setCustomization(3L, ConversationCustomization(title = "Удалённый"))
            viewModel.clearAll()
            assertEquals(1, trash.cleared)
            assertTrue(trash.entries.value.isEmpty())
            assertTrue("clear should prune orphan chat data", customizations.state.value.isEmpty())
        }
}
