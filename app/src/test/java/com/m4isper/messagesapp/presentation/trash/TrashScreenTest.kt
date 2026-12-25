package com.m4isper.messagesapp.presentation.trash

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeCustomizationStore
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSimChoiceStore
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrashScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakeTrash : TrashRepository {
        val entries = MutableStateFlow<List<TrashEntry>>(emptyList())
        val removed = mutableListOf<String>()
        val restored = mutableListOf<String>()
        var cleared = 0

        override fun observeEntries(): Flow<List<TrashEntry>> = entries

        override suspend fun save(
            title: String,
            messages: List<BackupMessage>,
            deletedAtMillis: Long,
            sourceThreadId: Long?,
        ): String = "id"

        override suspend fun restore(id: String): Boolean {
            restored += id
            entries.value = entries.value.filterNot { it.id == id }
            return true
        }

        override suspend fun remove(id: String) {
            removed += id
            entries.value = entries.value.filterNot { it.id == id }
        }

        override suspend fun removeAll() {
            cleared++
            entries.value = emptyList()
        }

        override suspend fun prune(nowMillis: Long) = Unit
    }

    private val trash = FakeTrash()

    private fun setScreen() {
        val viewModel =
            TrashViewModel(
                trash = trash,
                pruneOrphans =
                    PruneOrphanChatDataUseCase(
                        conversations = FakeConversationRepository(),
                        flagsStore = FakeFlagsStore(),
                        customizationStore = FakeCustomizationStore(),
                        draftStore = FakeDraftStore(),
                        simChoiceStore = FakeSimChoiceStore(),
                    ),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                TrashScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    @Test
    fun `clear all asks for confirmation and empties the trash`() {
        trash.entries.value = listOf(TrashEntry("a", "Анна", 1_000L, 2, "Привет"))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("trash_item_a").assertExists()
        compose.onNodeWithTag("trash_clear_all").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("trash_clear_confirm").assertExists()

        compose.onNodeWithTag("trash_clear_cancel").performClick()
        compose.waitForIdle()
        assertEquals(0, trash.cleared)
        compose.onNodeWithTag("trash_item_a").assertExists()

        compose.onNodeWithTag("trash_clear_all").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("trash_clear_confirm").performClick()
        compose.waitForIdle()

        assertEquals(1, trash.cleared)
        assertTrue(trash.entries.value.isEmpty())
        compose.onNodeWithTag("trash_item_a").assertDoesNotExist()
        compose.onNodeWithText("Trash is empty").assertExists()
    }

    @Test
    fun `restore and delete forever work from the item card`() {
        trash.entries.value =
            listOf(
                TrashEntry("a", "Анна", 1_000L, 2, "Привет"),
                TrashEntry("b", "Борис", 2_000L, 1, "Пока"),
            )
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("trash_restore_a").performClick()
        compose.waitForIdle()
        assertEquals(listOf("a"), trash.restored)
        compose.onNodeWithTag("trash_item_a").assertDoesNotExist()
        compose.onNodeWithTag("trash_item_b").assertExists()

        compose.onNodeWithTag("trash_delete_b").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("trash_delete_confirm").performClick()
        compose.waitForIdle()

        assertEquals(listOf("b"), trash.removed)
        assertTrue(trash.entries.value.isEmpty())
        compose.onNodeWithText("Trash is empty").assertExists()
    }
}
