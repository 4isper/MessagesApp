package com.m4isper.messagesapp.presentation.locked

import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.security.ChatLockSession
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSecurityStore
import com.m4isper.messagesapp.testing.FakeSpamStore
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LockedViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val security = FakeSecurityStore()
    private val drafts = FakeDraftStore()
    private val session = ChatLockSession()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): LockedViewModel =
        LockedViewModel(
            observeConversationList =
                ObserveConversationListUseCase(conversations, archive, block, flags, FakeSpamStore()),
            observeSecurity = ObserveSecurityUseCase(security),
            observeDrafts = ObserveDraftsUseCase(drafts),
            deleteConversationUseCase = DeleteConversationUseCase(conversations),
            session = session,
        )

    private fun TestScope.collectState(viewModel: LockedViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    private fun conversation(threadId: Long): ConversationSummary =
        ConversationSummary(
            threadId = threadId,
            participants = listOf(Participant(address = "+79990001122")),
            snippet = "Привет",
            dateMillis = threadId * 1_000L,
            unreadCount = 0,
            messageCount = 1,
        )

    private fun enableLockAndLockChats(vararg threadIds: Long) {
        security.state.value = AppSecurity(appLockEnabled = true, pinHash = hashPin("1234"))
        flags.state.value = flags.state.value.copy(lockedThreadIds = threadIds.toSet())
    }

    @Test
    fun `locked chats stay gated until the pin or biometrics unlock the screen`() =
        runTest {
            conversations.conversations.value = listOf(conversation(1L), conversation(2L))
            enableLockAndLockChats(1L)
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val gated = viewModel.uiState.value
            assertTrue(gated.ready)
            assertTrue(gated.appLockEnabled)
            assertFalse(gated.unlocked)
            assertEquals(listOf(1L), (gated.content as Loadable.Content).data.map { it.threadId })

            viewModel.unlock()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.unlocked)
            assertTrue(session.isUnlocked(99L))
        }

    @Test
    fun `without app lock the locked list is shown instead of a dead end`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.unlocked)
            assertEquals(Loadable.Empty, viewModel.uiState.value.content)
        }

    @Test
    fun `deleting a locked chat hides it immediately and undo restores it`() =
        runTest {
            conversations.conversations.value = listOf(conversation(1L))
            enableLockAndLockChats(1L)
            session.unlockLockedList()
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.deleteConversation(1L)
            runCurrent()
            assertEquals(Loadable.Empty, viewModel.uiState.value.content)

            viewModel.undoDelete()
            runCurrent()
            val restored = viewModel.uiState.value.content as Loadable.Content
            assertEquals(listOf(1L), restored.data.map { it.threadId })
            assertEquals(setOf(1L), viewModel.uiState.value.revealThreadIds)

            viewModel.onRevealHandled()
            runCurrent()
            assertTrue(
                viewModel.uiState.value.revealThreadIds
                    .isEmpty(),
            )
        }
}
