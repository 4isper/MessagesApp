package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.usecase.AddScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.ClearDraftUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadDraftUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationUnreadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RetryMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SaveDraftUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeMessageRepository
import com.m4isper.messagesapp.testing.FakeMessageSender
import com.m4isper.messagesapp.testing.FakeScheduledStore
import com.m4isper.messagesapp.testing.FakeSecurityStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSimChoiceStore
import com.m4isper.messagesapp.testing.FakeSimRepository
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeTemplatesStore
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ChatViewModelTest {
    private val messages = FakeMessageRepository()
    private val sender = FakeMessageSender()
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val drafts = FakeDraftStore()
    private val templates = FakeTemplatesStore()
    private val scheduled = FakeScheduledStore()
    private val sims = FakeSimRepository()
    private val simChoice = FakeSimChoiceStore()
    private val settings = FakeSettingsStore()
    private val security = FakeSecurityStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ChatViewModel =
        ChatViewModel(
            observeMessages = ObserveMessagesUseCase(messages),
            sendMessageUseCase = SendMessageUseCase(sender),
            retryMessageUseCase = RetryMessageUseCase(sender),
            deleteMessageUseCase = DeleteMessageUseCase(messages),
            markConversationRead = MarkConversationReadUseCase(conversations),
            markConversationUnread = MarkConversationUnreadUseCase(conversations),
            observeConversationList =
                ObserveConversationListUseCase(conversations, archive, block, flags, FakeSpamStore()),
            observeTemplates = ObserveTemplatesUseCase(templates),
            observeScheduled = ObserveScheduledMessagesUseCase(scheduled),
            addScheduledMessage = AddScheduledMessageUseCase(scheduled),
            cancelScheduledMessage = CancelScheduledMessageUseCase(scheduled),
            alarmScheduler = ScheduledSendAlarmScheduler(RuntimeEnvironment.getApplication()),
            loadDraft = LoadDraftUseCase(drafts),
            saveDraft = SaveDraftUseCase(drafts),
            clearDraft = ClearDraftUseCase(drafts),
            loadSims = LoadSimsUseCase(sims),
            loadSimChoice = LoadSimChoiceUseCase(simChoice),
            saveSimChoice = SaveSimChoiceUseCase(simChoice),
            observeSettings = ObserveSettingsUseCase(settings),
        )

    private fun TestScope.collectState(viewModel: ChatViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    private fun message(
        id: Long,
        status: MessageStatus,
        outgoing: Boolean = true,
        isMms: Boolean = false,
    ): Message =
        Message(
            id = id,
            threadId = 7L,
            address = "+79990001122",
            body = "Текст $id",
            timestampMillis = id,
            direction = if (outgoing) MessageDirection.OUTGOING else MessageDirection.INCOMING,
            status = status,
            isRead = true,
            isMms = isMms,
        )

    @Test
    fun `retryAllFailed resends every failed sms and ignores mms sent and incoming`() =
        runTest {
            messages.setMessages(
                7L,
                listOf(
                    message(1, MessageStatus.FAILED),
                    message(2, MessageStatus.FAILED),
                    message(3, MessageStatus.FAILED, isMms = true),
                    message(4, MessageStatus.SENT),
                    message(5, MessageStatus.RECEIVED, outgoing = false),
                ),
            )
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.retryAllFailed()
            advanceUntilIdle()

            assertEquals(listOf(1L, 2L), sender.resent.map { it.id })
            assertNull(viewModel.uiState.value.event)
        }

    @Test
    fun `retryAllFailed reports the first rejection`() =
        runTest {
            messages.setMessages(7L, listOf(message(1, MessageStatus.FAILED), message(2, MessageStatus.FAILED)))
            sender.resendResult = { SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT) }
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.retryAllFailed()
            advanceUntilIdle()

            assertEquals(2, sender.resent.size)
            assertEquals(ChatEvent.SendFailed(SendFailureReason.NO_RECIPIENT), viewModel.uiState.value.event)
        }

    @Test
    fun `send delivers broadcast to every extra recipient and switches to created thread`() =
        runTest {
            sender.sendResult = { address, _ ->
                SendMessageResult.Queued(if (address == "+79990001122") 42L else 99L)
            }
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(
                threadId = null,
                address = "+79990001122",
                title = "+79990001122, +79990003344",
                contactId = null,
                extraAddresses = listOf("+79990003344", "+79990001122", " "),
            )
            advanceUntilIdle()
            viewModel.onDraftChange("Привет")
            viewModel.send()
            advanceUntilIdle()

            assertEquals(listOf("+79990001122", "+79990003344"), sender.sent.map { it.address })
            assertTrue(sender.sent.all { it.body == "Привет" })
            assertEquals(listOf(null, null), sender.sent.map { it.threadId })
            assertEquals("", viewModel.uiState.value.draft)
            assertEquals(42L, viewModel.uiState.value.threadId)
            assertEquals("+79990001122", viewModel.uiState.value.address)
        }

    @Test
    fun `forward to an existing group sends all participants once and clears extras`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(
                threadId = 7L,
                address = "+79990001122",
                title = "Группа",
                contactId = null,
                prefill = "Пересланное",
                extraAddresses = listOf("+79990003344"),
            )
            advanceUntilIdle()
            assertEquals("Пересланное", viewModel.uiState.value.draft)

            viewModel.send()
            advanceUntilIdle()

            assertEquals(listOf("+79990001122", "+79990003344"), sender.sent.map { it.address })
            assertEquals(listOf(7L, null), sender.sent.map { it.threadId })
            assertTrue(sender.sent.all { it.body == "Пересланное" })

            viewModel.onDraftChange("Второе")
            viewModel.send()
            advanceUntilIdle()

            assertEquals(3, sender.sent.size)
            assertEquals("+79990001122", sender.sent.last().address)
            assertEquals(7L, sender.sent.last().threadId)
        }

    @Test
    fun `scheduleDraft stores message and clears the draft`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Завтра")

            viewModel.scheduleDraft(3_600_000L)
            advanceUntilIdle()

            val stored = scheduled.state.value.single()
            assertEquals("+79990001122", stored.address)
            assertEquals("Завтра", stored.body)
            assertEquals(7L, stored.threadId)
            assertEquals("", viewModel.uiState.value.draft)
            assertNull(drafts.drafts.value["thread:7"])
        }

    @Test
    fun `scheduleDraftAt stores exact time and ignores the past`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Позже")

            viewModel.scheduleDraftAt(System.currentTimeMillis() - 1_000L)
            advanceUntilIdle()
            assertTrue(scheduled.state.value.isEmpty())
            assertEquals("Позже", viewModel.uiState.value.draft)

            val sendAt = System.currentTimeMillis() + 7_200_000L
            viewModel.scheduleDraftAt(sendAt)
            advanceUntilIdle()

            val stored = scheduled.state.value.single()
            assertEquals(sendAt, stored.sendAtMillis)
            assertEquals("Позже", stored.body)
            assertEquals("", viewModel.uiState.value.draft)
        }
}
