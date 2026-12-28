package com.m4isper.messagesapp.presentation.archive

import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeStarredStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiveViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val drafts = FakeDraftStore()
    private val folders = FakeChatFolderStore()
    private val starred = FakeStarredStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun summary(
        threadId: Long,
        title: String,
        snippet: String,
        date: Long,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title)),
        snippet = snippet,
        dateMillis = date,
        unreadCount = 0,
        messageCount = 1,
    )

    private fun createViewModel(): ArchiveViewModel =
        ArchiveViewModel(
            observeConversationList = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
            setConversationArchived = SetConversationArchivedUseCase(archive),
            deleteConversationUseCase = DeleteConversationUseCase(conversations),
            observeDrafts = ObserveDraftsUseCase(drafts),
            observeChatFolders = ObserveChatFoldersUseCase(folders),
            observeStarredMessages = ObserveStarredMessagesUseCase(starred, conversations),
            searchMessages = SearchMessagesUseCase(conversations, starred),
            setChatFolders = SetChatFoldersUseCase(folders),
        )

    private fun TestScope.collectState(viewModel: ArchiveViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    private fun ArchiveViewModel.visibleIds(): List<Long> =
        ((uiState.value.content as Loadable.Content).data).map { conversation -> conversation.threadId }

    @Test
    fun `folder filter and query narrow archived chats and clear restores them`() =
        runTest {
            conversations.conversations.value =
                listOf(
                    summary(1L, "Анна", "Привет", 300L),
                    summary(2L, "Борис", "Дела", 200L),
                    summary(3L, "Работа", "Отчёт", 100L),
                )
            archive.archived.value = setOf(1L, 2L, 3L)
            folders.state.value =
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья"), ChatFolder("f2", "Работа")),
                    assignments = mapOf(1L to "f1", 2L to "f2", 3L to "f2"),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())

            viewModel.setFolderFilter("f2")
            advanceUntilIdle()
            assertEquals(listOf(2L, 3L), viewModel.visibleIds())

            conversations.searchResult = listOf(SearchMessageHit(2L, "sms-20", "+79990002", "Борис", 210L))
            viewModel.setQuery("Борис")
            advanceUntilIdle()
            assertEquals("Борис", viewModel.uiState.value.query)
            assertEquals(listOf(2L), viewModel.visibleIds())
            assertEquals(
                listOf(2L),
                viewModel.uiState.value.searchHits
                    .map { hit -> hit.threadId },
            )

            viewModel.clearFilters()
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.selectedFolderId)
            assertEquals("", viewModel.uiState.value.query)
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
        }

    @Test
    fun `search returns only hits and chats from archived threads`() =
        runTest {
            conversations.conversations.value =
                listOf(
                    summary(1L, "Анна", "Привет", 300L),
                    summary(2L, "Борис", "Дела", 200L),
                    summary(3L, "Работа", "Отчёт", 100L),
                )
            archive.archived.value = setOf(1L, 2L)
            conversations.searchResult =
                listOf(
                    SearchMessageHit(2L, "sms-20", "+79990002", "секрет", 250L),
                    SearchMessageHit(3L, "sms-30", "+79990003", "секрет", 150L),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setQuery("секрет")
            advanceUntilIdle()

            assertEquals(
                listOf("sms-20"),
                viewModel.uiState.value.searchHits
                    .map { hit -> hit.messageKey },
            )
            assertTrue(viewModel.visibleIds().isEmpty())
        }

    @Test
    fun `starred operator filters archived chats and hits by starred messages`() =
        runTest {
            conversations.conversations.value =
                listOf(
                    summary(1L, "Анна", "Привет", 300L),
                    summary(2L, "Борис", "Дела", 200L),
                    summary(3L, "Работа", "Отчёт", 100L),
                )
            archive.archived.value = setOf(1L, 2L)
            starred.keys.value = setOf("sms-10", "sms-30")
            conversations.messagesByKeys =
                mapOf(
                    "sms-10" to SearchMessageHit(1L, "sms-10", "+79990001", "Избранное", 300L),
                    "sms-30" to SearchMessageHit(3L, "sms-30", "+79990003", "Избранное", 100L),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setQuery("избранные")
            advanceUntilIdle()

            assertEquals(listOf(1L), viewModel.visibleIds())
            assertEquals(
                listOf("sms-10"),
                viewModel.uiState.value.searchHits
                    .map { hit -> hit.messageKey },
            )
        }

    @Test
    fun `batch actions unarchive assign folder and delete selected archived chats`() =
        runTest {
            conversations.conversations.value =
                listOf(
                    summary(1L, "Анна", "Привет", 300L),
                    summary(2L, "Борис", "Дела", 200L),
                    summary(3L, "Работа", "Отчёт", 100L),
                )
            archive.archived.value = setOf(1L, 2L, 3L)
            folders.state.value = ChatFolders(folders = listOf(ChatFolder("f1", "Семья")))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.unarchiveConversations(setOf(1L, 2L))
            advanceUntilIdle()
            assertFalse(1L in archive.archived.value)
            assertFalse(2L in archive.archived.value)
            assertTrue(3L in archive.archived.value)

            viewModel.assignFolderToThreads(setOf(2L, 3L), "f1")
            advanceUntilIdle()
            assertEquals("f1", folders.state.value.assignments[2L])
            assertEquals("f1", folders.state.value.assignments[3L])

            viewModel.assignFolderToThreads(setOf(2L), folderId = null)
            advanceUntilIdle()
            assertNull(folders.state.value.assignments[2L])
            assertEquals("f1", folders.state.value.assignments[3L])

            viewModel.deleteConversations(setOf(3L))
            advanceUntilIdle()
            assertTrue(conversations.deletedThreads.contains(3L))
        }

    @Test
    fun `undo delete in archive restores rows and requests reveal`() =
        runTest {
            conversations.conversations.value =
                listOf(
                    summary(1L, "Анна", "Привет", 300L),
                    summary(2L, "Борис", "Дела", 200L),
                    summary(3L, "Работа", "Отчёт", 100L),
                )
            archive.archived.value = setOf(1L, 2L)
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.deleteConversations(setOf(1L, 2L))
            runCurrent()
            assertTrue(viewModel.visibleIds().isEmpty())
            assertTrue(conversations.deletedThreads.isEmpty())

            viewModel.undoDelete()
            runCurrent()
            assertEquals(listOf(1L, 2L), viewModel.visibleIds())
            assertEquals(setOf(1L, 2L), viewModel.uiState.value.revealThreadIds)
            assertTrue(conversations.deletedThreads.isEmpty())

            viewModel.onRevealHandled()
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.revealThreadIds
                    .isEmpty(),
            )
        }

    @Test
    fun `archive search hides hits of a chat pending deletion and refreshes after provider change`() =
        runTest {
            conversations.conversations.value =
                listOf(
                    summary(1L, "Анна", "Привет", 300L),
                    summary(2L, "Борис", "Дела", 200L),
                    summary(3L, "Работа", "Отчёт", 100L),
                )
            archive.archived.value = setOf(1L, 2L, 3L)
            conversations.searchResult =
                listOf(
                    SearchMessageHit(3L, "sms-30", "+79990003", "Работа", 100L),
                    SearchMessageHit(2L, "sms-20", "+79990002", "Борис", 200L),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            viewModel.setQuery("Отчёт")
            advanceUntilIdle()
            assertEquals(
                listOf(3L, 2L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            viewModel.deleteConversation(3L)
            runCurrent()
            assertEquals(
                listOf(2L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            viewModel.undoDelete()
            runCurrent()
            assertEquals(
                listOf(3L, 2L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            // После коммита удаления провайдер отдаёт новый список — поиск пересчитывается.
            conversations.searchResult = listOf(SearchMessageHit(2L, "sms-20", "+79990002", "Борис", 200L))
            conversations.conversations.value = conversations.conversations.value.filterNot { it.threadId == 3L }
            advanceUntilIdle()
            assertEquals(
                listOf(2L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )
        }
}
