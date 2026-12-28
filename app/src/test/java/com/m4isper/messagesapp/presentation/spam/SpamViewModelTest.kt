package com.m4isper.messagesapp.presentation.spam

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSpamRulesUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamAddressUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamRulesUseCase
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class SpamViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()

    private val spamConversation =
        ConversationSummary(
            threadId = 11L,
            participants = listOf(Participant(address = "+79990001122", displayName = "Спам-рассылка")),
            snippet = "Выигрыш ждёт",
            dateMillis = 1000L,
            unreadCount = 1,
            messageCount = 1,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SpamViewModel =
        SpamViewModel(
            observeConversationList =
                ObserveConversationListUseCase(
                    conversations = conversations,
                    archiveStore = archive,
                    blockStore = block,
                    flagsStore = flags,
                    spamStore = spam,
                ),
            observeSpamRules = ObserveSpamRulesUseCase(spam),
            setSpamRules = SetSpamRulesUseCase(spam),
            setSpamAddress = SetSpamAddressUseCase(spam),
            blockConversation = BlockConversationUseCase(block),
        )

    private fun TestScope.collectState(viewModel: SpamViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    @Test
    fun `spam section lists spam conversations and rules`() =
        runTest {
            conversations.conversations.value = listOf(spamConversation)
            spam.addresses.value = setOf("+79990001122")
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(listOf(spamConversation), viewModel.uiState.value.conversations)
            assertEquals(SpamRules(), viewModel.uiState.value.rules)
        }

    @Test
    fun `not spam returns conversation to active list`() =
        runTest {
            conversations.conversations.value = listOf(spamConversation)
            spam.addresses.value = setOf("+79990001122")
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.notSpam("+7 999 000-11-22")
            advanceUntilIdle()

            assertTrue(
                viewModel.uiState.value.conversations
                    .isEmpty(),
            )
            assertTrue(spam.addresses.value.isEmpty())
        }

    @Test
    fun `block removes spam mark and blocks participants`() =
        runTest {
            conversations.conversations.value = listOf(spamConversation)
            spam.addresses.value = setOf("+79990001122")
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.block(spamConversation)
            advanceUntilIdle()

            assertTrue(spam.addresses.value.isEmpty())
            assertEquals(setOf("+79990001122"), block.addresses.value)
        }

    @Test
    fun `rules support unknown senders keywords and normalized masks`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setUnknownSenders(true)
            viewModel.addKeyword("  кредит  ")
            viewModel.addKeyword("   ")
            viewModel.addPattern("+7 (999) *")
            viewModel.addPattern("abc")
            viewModel.addPattern("900")
            advanceUntilIdle()

            assertEquals(
                SpamRules(
                    filterUnknownSenders = true,
                    keywords = setOf("кредит"),
                    patterns = setOf("7999*", "900"),
                ),
                viewModel.uiState.value.rules,
            )

            viewModel.removeKeyword("кредит")
            viewModel.removePattern("+7999*")
            advanceUntilIdle()

            assertEquals(
                SpamRules(filterUnknownSenders = true, patterns = setOf("900")),
                viewModel.uiState.value.rules,
            )
        }
}
