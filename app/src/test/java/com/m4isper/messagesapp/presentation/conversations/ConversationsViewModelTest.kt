package com.m4isper.messagesapp.presentation.conversations

import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.PhoneContact
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.LoadPhoneContactsUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationUnreadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSavedSearchesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveSavedSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationCustomizationUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationPinnedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.UnblockAddressUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.UNDO_TIMEOUT_MILLIS
import com.m4isper.messagesapp.presentation.snooze.SnoozeAlarmScheduler
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import com.m4isper.messagesapp.testing.FakeContactsRepository
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeCustomizationStore
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSavedSearchStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeStarredStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ConversationsViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val customization = FakeCustomizationStore()
    private val drafts = FakeDraftStore()
    private val folders = FakeChatFolderStore()
    private val starred = FakeStarredStore()
    private val savedSearches = FakeSavedSearchStore()
    private val contacts = FakeContactsRepository()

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
        unread: Int = 0,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title)),
        snippet = snippet,
        dateMillis = date,
        unreadCount = unread,
        messageCount = 1,
    )

    private fun createViewModel(): ConversationsViewModel =
        ConversationsViewModel(
            observeConversationList =
                ObserveConversationListUseCase(conversations, archive, block, flags, spam, customization),
            deleteConversationUseCase = DeleteConversationUseCase(conversations),
            setConversationArchived = SetConversationArchivedUseCase(archive),
            blockConversationUseCase = BlockConversationUseCase(block),
            unblockAddress = UnblockAddressUseCase(block),
            markConversationReadUseCase = MarkConversationReadUseCase(conversations),
            markConversationUnreadUseCase = MarkConversationUnreadUseCase(conversations),
            setConversationPinned = SetConversationPinnedUseCase(flags),
            setConversationMuted = SetConversationMutedUseCase(flags),
            setConversationSnoozedUntil = SetConversationSnoozedUntilUseCase(flags),
            clearConversationSnooze = ClearConversationSnoozeUseCase(flags),
            snoozeAlarmScheduler = SnoozeAlarmScheduler(RuntimeEnvironment.getApplication()),
            setConversationCustomization = SetConversationCustomizationUseCase(customization),
            searchMessages = SearchMessagesUseCase(conversations, starred),
            observeDrafts = ObserveDraftsUseCase(drafts),
            loadPhoneContacts = LoadPhoneContactsUseCase(contacts),
            observeSavedSearches = ObserveSavedSearchesUseCase(savedSearches),
            saveSearch = SaveSearchUseCase(savedSearches),
            removeSavedSearch = RemoveSavedSearchUseCase(savedSearches),
            observeChatFolders = ObserveChatFoldersUseCase(folders),
            setChatFolders = SetChatFoldersUseCase(folders),
            observeStarredMessages = ObserveStarredMessagesUseCase(starred, conversations),
        )

    private fun TestScope.collectState(viewModel: ConversationsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    private fun ConversationsViewModel.visibleIds(): List<Long> =
        ((uiState.value.content as Loadable.Content).data).active.map { it.threadId }

    private fun seedThree() {
        conversations.conversations.value =
            listOf(
                summary(1L, "Анна", "Привет", 300L, unread = 1),
                summary(2L, "Борис", "Дела", 200L),
                summary(3L, "Валерия", "Отчёт", 100L),
            )
    }

    @Test
    fun `initial load exposes active conversations and unread counts`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.content is Loadable.Content)
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertEquals(1, state.filterCounts[ConversationFilter.ALL])
            assertEquals(0, state.folderCounts.size)
            assertTrue(state.revealThreadIds.isEmpty())
        }

    @Test
    fun `archive emits event hides chat and undo restores it with reveal request`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.archiveConversation(1L)
            advanceUntilIdle()
            assertEquals(setOf(1L), archive.archived.value)
            assertEquals(ConversationsEvent.Archived(setOf(1L)), viewModel.uiState.value.event)
            assertEquals(listOf(2L, 3L), viewModel.visibleIds())

            viewModel.onEventHandled()
            viewModel.undo(ConversationsEvent.Archived(setOf(1L)))
            advanceUntilIdle()
            assertTrue(archive.archived.value.isEmpty())
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertEquals(setOf(1L), viewModel.uiState.value.revealThreadIds)

            viewModel.onRevealHandled()
            assertTrue(
                viewModel.uiState.value.revealThreadIds
                    .isEmpty(),
            )
        }

    @Test
    fun `delete hides chat immediately and undo restores it without touching provider`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.deleteConversation(1L)
            runCurrent()
            assertEquals(ConversationsEvent.Deleted(1L), viewModel.uiState.value.event)
            assertEquals(
                setOf(1L),
                viewModel.uiState.value.deleteWindow
                    ?.threadIds,
            )
            assertEquals(listOf(2L, 3L), viewModel.visibleIds())
            assertTrue(conversations.deletedThreads.isEmpty())

            viewModel.undo(ConversationsEvent.Deleted(1L))
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.deleteWindow)
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertEquals(setOf(1L), viewModel.uiState.value.revealThreadIds)
            assertTrue(conversations.deletedThreads.isEmpty())
        }

    @Test
    fun `delete commits to provider after the undo window and reports failure`() =
        runTest {
            seedThree()
            conversations.deleteResult = false
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.deleteConversation(1L)
            advanceUntilIdle()
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()

            assertEquals(listOf(1L), conversations.deletedThreads)
            assertTrue(
                viewModel.uiState.value.deleteWindow
                    ?.closing == true,
            )
            assertEquals(ConversationsEvent.DeleteFailed, viewModel.uiState.value.event)
        }

    @Test
    fun `delete while the window is committing is ignored without a false snackbar`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.deleteConversation(1L)
            advanceUntilIdle()
            advanceTimeBy(UNDO_TIMEOUT_MILLIS + 1)
            runCurrent()
            assertEquals(listOf(1L), conversations.deletedThreads)
            viewModel.onEventHandled()

            viewModel.deleteConversation(2L)
            runCurrent()
            assertEquals(listOf(1L), conversations.deletedThreads)
            assertFalse(viewModel.uiState.value.event is ConversationsEvent.Deleted)
        }

    @Test
    fun `batch delete hides every selected chat and undo restores all of them`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.deleteConversations(setOf(1L, 2L))
            runCurrent()
            assertEquals(listOf(3L), viewModel.visibleIds())
            assertEquals(
                setOf(1L, 2L),
                viewModel.uiState.value.deleteWindow
                    ?.threadIds,
            )

            viewModel.undo(ConversationsEvent.Deleted(1L))
            advanceUntilIdle()
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertEquals(setOf(1L, 2L), viewModel.uiState.value.revealThreadIds)
        }

    @Test
    fun `archive while the snackbar is visible keeps both chats archived`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.archiveConversation(1L)
            advanceUntilIdle()
            viewModel.archiveConversation(2L)
            advanceUntilIdle()

            assertEquals(setOf(1L, 2L), archive.archived.value)
            assertEquals(listOf(3L), viewModel.visibleIds())
        }

    @Test
    fun `block emits addresses and thread id and undo unblocks with reveal`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            val target = (viewModel.uiState.value.content as Loadable.Content).data.active.first()

            viewModel.blockConversation(target)
            advanceUntilIdle()
            assertEquals(setOf("+79990001"), block.addresses.value)
            assertEquals(
                ConversationsEvent.Blocked(listOf("+79990001"), 1L),
                viewModel.uiState.value.event,
            )
            assertEquals(listOf(2L, 3L), viewModel.visibleIds())

            viewModel.undo(ConversationsEvent.Blocked(listOf("+79990001"), 1L))
            advanceUntilIdle()
            assertTrue(block.addresses.value.isEmpty())
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertEquals(setOf(1L), viewModel.uiState.value.revealThreadIds)
        }

    @Test
    fun `pinning moves chat to the top and muting marks it`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.togglePinned(3L, true)
            advanceUntilIdle()
            assertEquals(listOf(3L, 1L, 2L), viewModel.visibleIds())

            viewModel.toggleMuted(2L, true)
            advanceUntilIdle()
            assertEquals(setOf(2L), flags.state.value.mutedThreadIds)
            val active = (viewModel.uiState.value.content as Loadable.Content).data.active
            assertTrue(active.first { it.threadId == 2L }.muted)
        }

    @Test
    fun `smart filter narrows the list and counts unread chats`() =
        runTest {
            seedThree()
            flags.state.value = flags.state.value.copy(pinnedThreadIds = setOf(2L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(1, viewModel.uiState.value.filterCounts[ConversationFilter.ALL])

            viewModel.setFilter(ConversationFilter.UNREAD)
            advanceUntilIdle()
            assertEquals(listOf(1L), viewModel.visibleIds())
            assertEquals(ConversationFilter.UNREAD, viewModel.uiState.value.filter)

            viewModel.setFilter(ConversationFilter.ALL)
            advanceUntilIdle()
            assertEquals(listOf(2L, 1L, 3L), viewModel.visibleIds())
        }

    @Test
    fun `query filters conversations and searches messages after debounce`() =
        runTest {
            seedThree()
            conversations.searchResult = listOf(SearchMessageHit(3L, "sms-30", "+79990003", "Валерия", 90L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.onQueryChange("Отчёт")
            advanceUntilIdle()
            assertEquals(listOf(3L), viewModel.visibleIds())
            assertEquals(
                listOf(3L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            viewModel.onQueryChange("")
            advanceUntilIdle()
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertTrue(
                viewModel.uiState.value.searchHits
                    .isEmpty(),
            )
        }

    @Test
    fun `chat folders can be created assigned and deleted`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.createFolderAndAssign(1L, " Семья ")
            advanceUntilIdle()
            val folder =
                folders.state.value.folders
                    .single()
            assertEquals("Семья", folder.name)
            assertEquals(folder.id, folders.state.value.assignments[1L])

            viewModel.setFolderFilter(folder.id)
            advanceUntilIdle()
            assertEquals(listOf(1L), viewModel.visibleIds())

            viewModel.assignFolderToThreads(setOf(2L, 3L), folder.id)
            advanceUntilIdle()
            assertEquals(setOf(1L, 2L, 3L), folders.state.value.assignments.keys)

            viewModel.assignFolderToThreads(setOf(2L), null)
            advanceUntilIdle()
            assertFalse(2L in folders.state.value.assignments)

            viewModel.deleteFolder(folder.id)
            advanceUntilIdle()
            assertTrue(
                folders.state.value.folders
                    .isEmpty(),
            )
            assertTrue(
                folders.state.value.assignments
                    .isEmpty(),
            )
            assertNull(viewModel.uiState.value.selectedFolderId)
        }

    @Test
    fun `folder filter rejects unknown folder and resets with null`() =
        runTest {
            seedThree()
            folders.state.value =
                ChatFolders(
                    folders = listOf(ChatFolder("f1", "Семья")),
                    assignments = mapOf(1L to "f1"),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setFolderFilter("missing")
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.selectedFolderId)

            viewModel.setFolderFilter("f1")
            advanceUntilIdle()
            assertEquals(listOf(1L), viewModel.visibleIds())

            viewModel.setFolderFilter(null)
            advanceUntilIdle()
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
        }

    @Test
    fun `mark read unread and customization reach the stores`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.markConversationRead(1L)
            viewModel.markConversationUnread(2L)
            viewModel.markConversationsRead(setOf(2L, 3L))
            advanceUntilIdle()
            assertEquals(listOf(1L, 2L, 3L), conversations.readCalls)
            assertEquals(listOf(2L), conversations.unreadCalls)

            viewModel.setCustomization(1L, title = "  Мама ", note = "заметка", colorIndex = 2)
            advanceUntilIdle()
            val stored = customization.state.value.getValue(1L)
            assertEquals("Мама", stored.title)
            assertEquals("заметка", stored.note)
            assertEquals(2, stored.colorIndex)
        }

    @Test
    fun `contacts load fills the picker and failures leave it empty`() =
        runTest {
            contacts.contacts = listOf(PhoneContact(1L, "Анна", "+79990001111"))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.loadContacts()
            advanceUntilIdle()
            assertEquals(
                listOf("Анна"),
                viewModel.uiState.value.contacts
                    .map { it.displayName },
            )

            contacts.error = IllegalStateException("no permission")
            viewModel.loadContacts()
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.contacts
                    .isEmpty(),
            )
        }

    @Test
    fun `saved searches can be added and removed`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.saveSearchQuery("от Анны")
            advanceUntilIdle()
            assertEquals(listOf("от Анны"), viewModel.uiState.value.savedSearches)

            viewModel.removeSavedSearchQuery("от Анны")
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.savedSearches
                    .isEmpty(),
            )
        }

    @Test
    fun `snoozing moves chat to the snoozed section until it expires`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            val until = System.currentTimeMillis() + 120_000L

            viewModel.snoozeConversation(2L, until)
            advanceUntilIdle()
            assertEquals(until, flags.state.value.snoozedUntilMillis[2L])
            assertEquals(listOf(1L, 3L), viewModel.visibleIds())
            val list = (viewModel.uiState.value.content as Loadable.Content).data
            assertEquals(listOf(2L), list.snoozed.map { it.threadId })
        }

    @Test
    fun `refresh invalidates the shared list source`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            conversations.conversations.value = conversations.conversations.value + summary(4L, "Новый", "Текст", 50L)
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(listOf(1L, 2L, 3L, 4L), viewModel.visibleIds())
        }

    @Test
    fun `batch archive hides every selected chat and undo restores them with reveal`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.archiveConversations(setOf(1L, 2L))
            advanceUntilIdle()
            assertEquals(setOf(1L, 2L), archive.archived.value)
            assertEquals(ConversationsEvent.Archived(setOf(1L, 2L)), viewModel.uiState.value.event)
            assertEquals(listOf(3L), viewModel.visibleIds())

            viewModel.onEventHandled()
            viewModel.undo(ConversationsEvent.Archived(setOf(1L, 2L)))
            advanceUntilIdle()
            assertTrue(archive.archived.value.isEmpty())
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
            assertEquals(setOf(1L, 2L), viewModel.uiState.value.revealThreadIds)

            viewModel.onRevealHandled()
            assertTrue(
                viewModel.uiState.value.revealThreadIds
                    .isEmpty(),
            )
        }

    @Test
    fun `empty batch archive does nothing`() =
        runTest {
            seedThree()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.archiveConversations(emptySet())
            advanceUntilIdle()
            assertTrue(archive.archived.value.isEmpty())
            assertNull(viewModel.uiState.value.event)
            assertEquals(listOf(1L, 2L, 3L), viewModel.visibleIds())
        }

    @Test
    fun `search hits of a pending deleted chat are hidden and return on undo`() =
        runTest {
            seedThree()
            conversations.searchResult =
                listOf(
                    SearchMessageHit(3L, "sms-30", "+79990003", "Валерия", 90L),
                    SearchMessageHit(1L, "sms-10", "+79990001", "Анна", 300L),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            viewModel.onQueryChange("Отчёт")
            advanceUntilIdle()
            assertEquals(
                listOf(3L, 1L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            viewModel.deleteConversation(3L)
            runCurrent()
            assertEquals(
                listOf(1L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            viewModel.undo(ConversationsEvent.Deleted(3L))
            runCurrent()
            assertEquals(
                listOf(3L, 1L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )
        }

    @Test
    fun `search hits are recalculated when the conversation list changes`() =
        runTest {
            seedThree()
            conversations.searchResult = listOf(SearchMessageHit(3L, "sms-30", "+79990003", "Валерия", 90L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            viewModel.onQueryChange("Отчёт")
            advanceUntilIdle()
            assertEquals(
                listOf(3L),
                viewModel.uiState.value.searchHits
                    .map { it.threadId },
            )

            // Провайдер перестроился после удаления чата: поиск больше не находит его сообщений.
            conversations.searchResult = emptyList()
            conversations.conversations.value = conversations.conversations.value.filterNot { it.threadId == 3L }
            advanceUntilIdle()

            assertTrue(
                viewModel.uiState.value.searchHits
                    .isEmpty(),
            )
        }
}
