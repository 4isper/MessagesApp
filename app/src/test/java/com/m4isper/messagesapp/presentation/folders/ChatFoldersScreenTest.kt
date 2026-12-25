package com.m4isper.messagesapp.presentation.folders

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatFoldersScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val store = FakeChatFolderStore()

    private fun setScreen() {
        val viewModel =
            ChatFoldersViewModel(
                observeFolders = ObserveChatFoldersUseCase(store),
                setFolders = SetChatFoldersUseCase(store),
            )
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                ChatFoldersScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    @Test
    fun `empty state offers creating a folder only with a non-blank name`() {
        setScreen()

        compose.onNodeWithTag("chat_folders_empty").assertIsDisplayed()
        compose.onNodeWithTag("chat_folder_add").assertIsNotEnabled()

        compose.onNodeWithTag("chat_folder_add_name").performTextInput("Семья")
        compose.waitForIdle()
        compose.onNodeWithTag("chat_folder_add").assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(
            listOf("Семья"),
            store.state.value.folders
                .map { folder -> folder.name },
        )
        compose.onNodeWithTag("chat_folders_empty").assertDoesNotExist()
        compose.onAllNodesWithTag("chat_folder_item").assertCountEquals(1)
        compose.onNodeWithTag("chat_folder_add").assertIsNotEnabled()
    }

    @Test
    fun `folder order buttons move items and respect the edges`() {
        store.state.value =
            ChatFolders(folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")))
        setScreen()

        compose.onAllNodesWithTag("chat_folder_move_up")[0].assertIsNotEnabled()
        compose.onAllNodesWithTag("chat_folder_move_down")[1].assertIsNotEnabled()

        compose.onAllNodesWithTag("chat_folder_move_down")[0].performClick()
        compose.waitForIdle()
        assertEquals(
            listOf("Работа", "Семья"),
            store.state.value.folders
                .map { folder -> folder.name },
        )

        compose.onAllNodesWithTag("chat_folder_move_up")[1].performClick()
        compose.waitForIdle()
        assertEquals(
            listOf("Семья", "Работа"),
            store.state.value.folders
                .map { folder -> folder.name },
        )
    }

    @Test
    fun `rename dialog saves a new folder name and closes`() {
        store.state.value = ChatFolders(folders = listOf(ChatFolder("f1", "Семья")))
        setScreen()

        compose.onAllNodesWithTag("chat_folder_edit")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("chat_folder_rename_field").performTextClearance()
        compose.onNodeWithTag("chat_folder_rename_field").performTextInput("Друзья")
        compose.waitForIdle()
        compose.onNodeWithTag("chat_folder_rename_save").performClick()
        compose.waitForIdle()

        assertEquals(
            listOf("Друзья"),
            store.state.value.folders
                .map { folder -> folder.name },
        )
        compose.onNodeWithTag("chat_folder_rename_save").assertDoesNotExist()
    }

    @Test
    fun `delete removes the folder together with its chat assignments`() {
        store.state.value =
            ChatFolders(
                folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")),
                assignments = mapOf(7L to "f1", 8L to "f2"),
            )
        setScreen()

        compose.onAllNodesWithTag("chat_folder_delete")[0].performClick()
        compose.waitForIdle()

        assertEquals(
            listOf("f2"),
            store.state.value.folders
                .map { folder -> folder.id },
        )
        assertEquals(mapOf(8L to "f2"), store.state.value.assignments)
        compose.onAllNodesWithTag("chat_folder_item").assertCountEquals(1)
        assertTrue(
            store.state.value.folders
                .none { folder -> folder.id == "f1" },
        )
    }
}
