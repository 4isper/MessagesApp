package com.m4isper.messagesapp.presentation.snooze

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SnoozedViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val drafts = FakeDraftStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SnoozedViewModel =
        SnoozedViewModel(
            observeConversationList = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
            observeDrafts = ObserveDraftsUseCase(drafts),
            setSnoozedUntil = SetConversationSnoozedUntilUseCase(flags),
            clearSnooze = ClearConversationSnoozeUseCase(flags),
            deleteConversationUseCase = DeleteConversationUseCase(conversations),
            scheduler = SnoozeAlarmScheduler(RuntimeEnvironment.getApplication()),
        )

    private fun TestScope.collectState(viewModel: SnoozedViewModel) {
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

    @Test
    fun `snoozed chat is listed until woken and then disappears`() =
        runTest {
            conversations.conversations.value = listOf(conversation(1L), conversation(2L))
            val until = System.currentTimeMillis() + 60_000L
            flags.state.value = flags.state.value.copy(snoozedUntilMillis = mapOf(2L to until))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val listed = viewModel.uiState.value.content as Loadable.Content
            assertEquals(listOf(2L), listed.data.map { it.threadId })

            viewModel.wake(2L)
            advanceUntilIdle()

            assertTrue(
                flags.state.value.snoozedUntilMillis
                    .isEmpty(),
            )
            assertEquals(Loadable.Empty, viewModel.uiState.value.content)
        }

    @Test
    fun `an expired snooze is not shown in the snoozed screen`() =
        runTest {
            conversations.conversations.value = listOf(conversation(1L))
            flags.state.value =
                flags.state.value.copy(snoozedUntilMillis = mapOf(1L to System.currentTimeMillis() - 1_000L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(Loadable.Empty, viewModel.uiState.value.content)
        }
}
