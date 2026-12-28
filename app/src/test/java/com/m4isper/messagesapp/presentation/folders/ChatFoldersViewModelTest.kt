package com.m4isper.messagesapp.presentation.folders

import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatFoldersViewModelTest {
    private val store = FakeChatFolderStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ChatFoldersViewModel =
        ChatFoldersViewModel(
            observeFolders = ObserveChatFoldersUseCase(store),
            setFolders = SetChatFoldersUseCase(store),
        )

    private fun TestScope.collectState(viewModel: ChatFoldersViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    @Test
    fun `create trims and rejects blanks and duplicates`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.create("  Семья  ")
            advanceUntilIdle()
            viewModel.create("семья")
            advanceUntilIdle()
            viewModel.create("   ")
            advanceUntilIdle()

            assertEquals(
                listOf("Семья"),
                store.state.value.folders
                    .map { folder -> folder.name },
            )
        }

    @Test
    fun `rename keeps other folders and rejects a duplicate name`() =
        runTest {
            store.state.value =
                ChatFolders(folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.rename("f1", "Работа")
            advanceUntilIdle()
            viewModel.rename("f1", "Друзья")
            advanceUntilIdle()

            assertEquals(
                listOf("Друзья", "Работа"),
                store.state.value.folders
                    .map { folder -> folder.name },
            )
        }

    @Test
    fun `delete removes folder and its chat assignments`() =
        runTest {
            store.state.value =
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")),
                    assignments = mapOf(7L to "f1", 8L to "f2"),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.delete("f1")
            advanceUntilIdle()

            assertEquals(
                listOf("f2"),
                store.state.value.folders
                    .map { folder -> folder.id },
            )
            assertEquals(mapOf(8L to "f2"), store.state.value.assignments)
        }

    @Test
    fun `move swaps neighbours and ignores moves past the edges`() =
        runTest {
            store.state.value =
                ChatFolders(folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.move("f2", up = true)
            advanceUntilIdle()
            assertEquals(
                listOf("f2", "f1"),
                store.state.value.folders
                    .map { folder -> folder.id },
            )

            viewModel.move("f2", up = true)
            advanceUntilIdle()
            assertEquals(
                listOf("f2", "f1"),
                store.state.value.folders
                    .map { folder -> folder.id },
            )

            viewModel.move("f2", up = false)
            advanceUntilIdle()
            assertEquals(
                listOf("f1", "f2"),
                store.state.value.folders
                    .map { folder -> folder.id },
            )
            assertTrue(
                store.state.value.folders
                    .isNotEmpty(),
            )
        }
}
