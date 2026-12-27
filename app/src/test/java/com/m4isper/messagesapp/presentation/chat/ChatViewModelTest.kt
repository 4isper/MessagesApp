package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.ContactCard
import com.m4isper.messagesapp.domain.model.ContactPhone
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.usecase.AddScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.BuildContactVCardUseCase
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.ClearDraftUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadDraftUseCase
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSystemDefaultSimUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationUnreadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationFlagsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObservePinnedKeysUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredKeysUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RetryMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SaveDraftUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SendMmsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationAutoReplyTextUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationAutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationHidePreviewUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSoundUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationVibrationUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessagePinnedUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessageStarredUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamAddressUseCase
import com.m4isper.messagesapp.presentation.scheduled.ScheduledAttachmentFiles
import com.m4isper.messagesapp.presentation.security.ChatLockSession
import com.m4isper.messagesapp.presentation.snooze.SnoozeAlarmScheduler
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeContactCardRepository
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeDraftStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeMessageRepository
import com.m4isper.messagesapp.testing.FakeMessageSender
import com.m4isper.messagesapp.testing.FakeMmsAttachmentLoader
import com.m4isper.messagesapp.testing.FakeMmsSender
import com.m4isper.messagesapp.testing.FakePinnedStore
import com.m4isper.messagesapp.testing.FakeScheduledStore
import com.m4isper.messagesapp.testing.FakeSecurityStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSimChoiceStore
import com.m4isper.messagesapp.testing.FakeSimRepository
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeStarredStore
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
class ChatViewModelTest {
    private val messages = FakeMessageRepository()
    private val sender = FakeMessageSender()
    private val mmsSender = FakeMmsSender()
    private val attachmentLoader = FakeMmsAttachmentLoader()
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val drafts = FakeDraftStore()
    private val templates = FakeTemplatesStore()
    private val scheduled = FakeScheduledStore()
    private val sims = FakeSimRepository()
    private val simChoice = FakeSimChoiceStore()
    private val settings = FakeSettingsStore()
    private val security = FakeSecurityStore()
    private val starred = FakeStarredStore()
    private val pinned = FakePinnedStore()
    private val contactCards = FakeContactCardRepository()
    private val lockSession = ChatLockSession()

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
            sendMessageUseCase = SendMessageUseCase(sender, settings),
            sendMmsUseCase = SendMmsUseCase(mmsSender, settings),
            buildContactVCard = BuildContactVCardUseCase(contactCards),
            loadMmsAttachment = LoadMmsAttachmentUseCase(attachmentLoader),
            retryMessageUseCase = RetryMessageUseCase(sender, mmsSender),
            deleteMessageUseCase = DeleteMessageUseCase(messages),
            markConversationRead = MarkConversationReadUseCase(conversations),
            markConversationUnread = MarkConversationUnreadUseCase(conversations),
            observeConversationList =
                ObserveConversationListUseCase(conversations, archive, block, flags, spam),
            observeTemplates = ObserveTemplatesUseCase(templates),
            observeScheduled = ObserveScheduledMessagesUseCase(scheduled),
            addScheduledMessage = AddScheduledMessageUseCase(scheduled),
            cancelScheduledMessage = CancelScheduledMessageUseCase(scheduled),
            alarmScheduler = ScheduledSendAlarmScheduler(RuntimeEnvironment.getApplication()),
            loadDraft = LoadDraftUseCase(drafts),
            saveDraft = SaveDraftUseCase(drafts),
            clearDraft = ClearDraftUseCase(drafts),
            loadSims = LoadSimsUseCase(sims),
            loadSystemDefaultSim = LoadSystemDefaultSimUseCase(sims),
            loadSimChoice = LoadSimChoiceUseCase(simChoice),
            saveSimChoice = SaveSimChoiceUseCase(simChoice),
            observeSettings = ObserveSettingsUseCase(settings),
            observeStarredKeys = ObserveStarredKeysUseCase(starred),
            setMessageStarred = SetMessageStarredUseCase(starred),
            observePinnedKeys = ObservePinnedKeysUseCase(pinned),
            setMessagePinned = SetMessagePinnedUseCase(pinned),
            observeConversationFlags = ObserveConversationFlagsUseCase(flags),
            observeSecurity = ObserveSecurityUseCase(security),
            setConversationSound = SetConversationSoundUseCase(flags),
            setConversationVibration = SetConversationVibrationUseCase(flags),
            setConversationMuted = SetConversationMutedUseCase(flags),
            setConversationMutedUntil = SetConversationMutedUntilUseCase(flags),
            setConversationAutoReply = SetConversationAutoReplyUseCase(flags),
            setConversationAutoReplyText = SetConversationAutoReplyTextUseCase(flags),
            setConversationHidePreview = SetConversationHidePreviewUseCase(flags),
            snoozedUntil = SetConversationSnoozedUntilUseCase(flags),
            clearSnooze = ClearConversationSnoozeUseCase(flags),
            snoozeScheduler = SnoozeAlarmScheduler(RuntimeEnvironment.getApplication()),
            setConversationLock = SetConversationLockUseCase(flags),
            setAppLock = SetAppLockUseCase(security, flags),
            setSpamAddress = SetSpamAddressUseCase(spam),
            chatLockSession = lockSession,
            scheduledAttachmentFiles = ScheduledAttachmentFiles(RuntimeEnvironment.getApplication()),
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
    fun `toggleStarred adds and removes the message key and reflects it in state`() =
        runTest {
            val target = message(1, MessageStatus.SENT)
            messages.setMessages(7L, listOf(target))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.toggleStarred(target)
            advanceUntilIdle()
            assertEquals(setOf("sms-1"), starred.keys.value)
            assertEquals(setOf("sms-1"), viewModel.uiState.value.starredKeys)

            viewModel.toggleStarred(target)
            advanceUntilIdle()
            assertTrue(starred.keys.value.isEmpty())
            assertTrue(
                viewModel.uiState.value.starredKeys
                    .isEmpty(),
            )
        }

    @Test
    fun `deleting a starred message removes its key`() =
        runTest {
            val target = message(1, MessageStatus.SENT)
            messages.setMessages(7L, listOf(target))
            starred.keys.value = setOf("sms-1")
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.deleteMessage(target)
            advanceUntilIdle()

            assertTrue(starred.keys.value.isEmpty())
        }

    @Test
    fun `retryAllFailed resends failed sms and mms but ignores sent and incoming`() =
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
            assertEquals(listOf(3L), mmsSender.resent.map { it.id })
            assertNull(viewModel.uiState.value.event)
        }

    private fun smallAttachment(
        name: String = "photo.jpg",
        bytes: ByteArray = byteArrayOf(1, 2, 3),
    ): MmsAttachmentDraft = MmsAttachmentDraft("image/jpeg", name, bytes)

    @Test
    fun `send with attachments uses mms sender and clears draft and attachments`() =
        runTest {
            val attachment = smallAttachment()
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(attachment)
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Подпись")
            viewModel.addAttachments(listOf("content://pick/1"))
            advanceUntilIdle()
            assertEquals(listOf(attachment), viewModel.uiState.value.attachments)

            viewModel.send()
            advanceUntilIdle()

            assertTrue(sender.sent.isEmpty())
            val call = mmsSender.sent.single()
            assertEquals(7L, call.threadId)
            assertEquals(listOf("+79990001122"), call.addresses)
            assertEquals("Подпись", call.body)
            assertEquals("", call.subject)
            assertEquals(listOf(attachment), call.attachments)
            assertNull(call.subscriptionId)
            assertEquals("", viewModel.uiState.value.draft)
            assertTrue(
                viewModel.uiState.value.attachments
                    .isEmpty(),
            )
            assertNull(drafts.drafts.value["thread:7"])
        }

    @Test
    fun `send with attachment only sends blank body and new chat switches thread`() =
        runTest {
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(smallAttachment())
            mmsSender.nextThreadId = 55L
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = null, address = "+79990001122", title = "+79990001122", contactId = null)
            advanceUntilIdle()

            viewModel.send()
            advanceUntilIdle()
            assertTrue(mmsSender.sent.isEmpty())

            viewModel.addAttachments(listOf("content://pick/1"))
            advanceUntilIdle()
            viewModel.send()
            advanceUntilIdle()

            val call = mmsSender.sent.single()
            assertNull(call.threadId)
            assertEquals("", call.body)
            assertEquals(55L, viewModel.uiState.value.threadId)
            assertTrue(
                viewModel.uiState.value.attachments
                    .isEmpty(),
            )
        }

    @Test
    fun `addAttachments keeps valid files and reports first rejection`() =
        runTest {
            attachmentLoader.results["content://pick/ok"] = MmsAttachmentLoad.Loaded(smallAttachment())
            attachmentLoader.results["content://pick/big"] = MmsAttachmentLoad.TooLarge
            attachmentLoader.results["content://pick/bad"] = MmsAttachmentLoad.Failed
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.addAttachments(listOf("content://pick/ok", "content://pick/big", "content://pick/bad"))
            advanceUntilIdle()

            assertEquals(1, viewModel.uiState.value.attachments.size)
            assertEquals(ChatEvent.AttachmentRejected(AttachmentRejectReason.TOO_LARGE), viewModel.uiState.value.event)

            viewModel.onEventHandled()
            viewModel.addAttachments(listOf("content://pick/bad"))
            advanceUntilIdle()
            assertEquals(ChatEvent.AttachmentRejected(AttachmentRejectReason.FAILED), viewModel.uiState.value.event)
        }

    @Test
    fun `addAttachments enforces payload limit and attachment count`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("12345")
            attachmentLoader.results["content://pick/huge"] =
                MmsAttachmentLoad.Loaded(smallAttachment(bytes = ByteArray(MmsLimits.MAX_PAYLOAD_BYTES)))
            viewModel.addAttachments(listOf("content://pick/huge"))
            advanceUntilIdle()
            assertEquals(0, viewModel.uiState.value.attachments.size)
            assertEquals(ChatEvent.AttachmentRejected(AttachmentRejectReason.TOO_LARGE), viewModel.uiState.value.event)

            viewModel.onDraftChange("")
            viewModel.onEventHandled()
            val many =
                (1..MmsLimits.MAX_ATTACHMENTS).map { index ->
                    MmsAttachmentLoad.Loaded(smallAttachment(name = "photo$index.jpg", bytes = byteArrayOf(1)))
                }
            val uris = (1..MmsLimits.MAX_ATTACHMENTS + 1).map { index -> "content://pick/$index" }
            uris.forEachIndexed { index, uri ->
                if (index < many.size) attachmentLoader.results[uri] = many[index]
            }
            attachmentLoader.results[uris.last()] = MmsAttachmentLoad.Loaded(smallAttachment(bytes = byteArrayOf(1)))
            viewModel.addAttachments(uris)
            advanceUntilIdle()
            assertEquals(MmsLimits.MAX_ATTACHMENTS, viewModel.uiState.value.attachments.size)
            assertEquals(ChatEvent.AttachmentRejected(AttachmentRejectReason.TOO_MANY), viewModel.uiState.value.event)
        }

    @Test
    fun `removeAttachment removes the chosen item and open clears attachments`() =
        runTest {
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(smallAttachment("first.jpg"))
            attachmentLoader.results["content://pick/2"] = MmsAttachmentLoad.Loaded(smallAttachment("second.jpg"))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.addAttachments(listOf("content://pick/1", "content://pick/2"))
            advanceUntilIdle()
            assertEquals(2, viewModel.uiState.value.attachments.size)

            viewModel.removeAttachment(0)
            advanceUntilIdle()
            assertEquals(
                listOf("second.jpg"),
                viewModel.uiState.value.attachments
                    .map { it.fileName },
            )

            viewModel.open(threadId = 8L, address = "+79990002233", title = "Другой", contactId = null)
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.attachments
                    .isEmpty(),
            )
        }

    @Test
    fun `scheduleDraft stores scheduled mms with attachment files and clears the composer`() =
        runTest {
            val attachment = smallAttachment()
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(attachment)
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Позже")
            viewModel.addAttachments(listOf("content://pick/1"))
            advanceUntilIdle()

            viewModel.scheduleDraft(3_600_000L)
            advanceUntilIdle()

            val stored = scheduled.state.value.single()
            assertEquals("Позже", stored.body)
            assertTrue(stored.isMms)
            val savedAttachment = stored.attachments.single()
            assertEquals(attachment.contentType, savedAttachment.contentType)
            assertEquals(attachment.fileName, savedAttachment.fileName)
            assertTrue(java.io.File(savedAttachment.filePath).exists())
            assertTrue(
                java.io
                    .File(savedAttachment.filePath)
                    .readBytes()
                    .contentEquals(attachment.data),
            )
            assertEquals("", viewModel.uiState.value.draft)
            assertTrue(
                viewModel.uiState.value.attachments
                    .isEmpty(),
            )
        }

    @Test
    fun `subject only send uses mms sender and clears subject and field`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.showSubjectField()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.subjectVisible)
            viewModel.onSubjectChange("Тема")
            advanceUntilIdle()

            viewModel.send()
            advanceUntilIdle()

            assertTrue(sender.sent.isEmpty())
            val call = mmsSender.sent.single()
            assertEquals(listOf("+79990001122"), call.addresses)
            assertEquals("", call.body)
            assertEquals("Тема", call.subject)
            assertTrue(call.attachments.isEmpty())
            assertEquals("", viewModel.uiState.value.subject)
            assertFalse(viewModel.uiState.value.subjectVisible)
        }

    @Test
    fun `subject with text switches to mms and hide returns to sms`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Текст")
            viewModel.onSubjectChange("Тема")
            advanceUntilIdle()

            viewModel.send()
            advanceUntilIdle()

            assertTrue(sender.sent.isEmpty())
            assertEquals("Тема", mmsSender.sent.single().subject)
            assertEquals("Текст", mmsSender.sent.single().body)

            viewModel.onDraftChange("Обычное")
            viewModel.onSubjectChange("Убрать")
            viewModel.hideSubjectField()
            advanceUntilIdle()
            assertEquals("", viewModel.uiState.value.subject)
            assertFalse(viewModel.uiState.value.subjectVisible)
            viewModel.send()
            advanceUntilIdle()

            assertEquals(1, mmsSender.sent.size)
            assertEquals("Обычное", sender.sent.single().body)
        }

    @Test
    fun `group mms with extra addresses is sent once to every recipient`() =
        runTest {
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(smallAttachment())
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(
                threadId = 7L,
                address = "+79990001122",
                title = "Группа",
                contactId = null,
                extraAddresses = listOf("+79990003344"),
            )
            advanceUntilIdle()
            viewModel.addAttachments(listOf("content://pick/1"))
            advanceUntilIdle()

            viewModel.send()
            advanceUntilIdle()

            assertTrue(sender.sent.isEmpty())
            val call = mmsSender.sent.single()
            assertEquals(7L, call.threadId)
            assertEquals(listOf("+79990001122", "+79990003344"), call.addresses)
            assertTrue(
                viewModel.uiState.value.attachments
                    .isEmpty(),
            )
        }

    @Test
    fun `new multi address mms switches to the created group thread`() =
        runTest {
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(smallAttachment())
            mmsSender.nextThreadId = 88L
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(
                threadId = null,
                address = "+79990001122",
                title = "+79990001122, +79990003344",
                contactId = null,
                extraAddresses = listOf("+79990003344"),
            )
            advanceUntilIdle()
            viewModel.addAttachments(listOf("content://pick/1"))
            advanceUntilIdle()

            viewModel.send()
            advanceUntilIdle()

            val call = mmsSender.sent.single()
            assertNull(call.threadId)
            assertEquals(listOf("+79990001122", "+79990003344"), call.addresses)
            assertEquals(88L, viewModel.uiState.value.threadId)
        }

    @Test
    fun `scheduleDraft stores mms with subject and clears text and subject fields`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Позже")
            viewModel.onSubjectChange("Тема")
            advanceUntilIdle()

            viewModel.scheduleDraft(3_600_000L)
            advanceUntilIdle()

            val stored = scheduled.state.value.single()
            assertEquals("Позже", stored.body)
            assertEquals("Тема", stored.subject)
            assertTrue(stored.isMms)
            assertEquals("", viewModel.uiState.value.draft)
            assertEquals("", viewModel.uiState.value.subject)
        }

    @Test
    fun `rejected mms send keeps draft and attachments for another attempt`() =
        runTest {
            attachmentLoader.results["content://pick/1"] = MmsAttachmentLoad.Loaded(smallAttachment())
            mmsSender.sendResult = { _, _, _, _ -> SendMessageResult.Rejected(SendFailureReason.FAILED) }
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Текст")
            viewModel.addAttachments(listOf("content://pick/1"))
            advanceUntilIdle()

            viewModel.send()
            advanceUntilIdle()

            assertEquals(ChatEvent.SendFailed(SendFailureReason.FAILED), viewModel.uiState.value.event)
            assertEquals("Текст", viewModel.uiState.value.draft)
            assertEquals(1, viewModel.uiState.value.attachments.size)
            assertEquals(1, mmsSender.sent.size)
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

    @Test
    fun `chat sound and vibration are stored per thread and exposed in state`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.setChatSound("content://media/ringtone/1")
            viewModel.setChatVibration(false)
            advanceUntilIdle()

            assertEquals("content://media/ringtone/1", flags.state.value.soundUri(7L))
            assertTrue(flags.state.value.isVibrationOff(7L))
            assertEquals("content://media/ringtone/1", viewModel.uiState.value.chatSoundUri)
            assertFalse(viewModel.uiState.value.chatVibration)

            viewModel.setChatSound(null)
            viewModel.setChatVibration(true)
            advanceUntilIdle()

            assertNull(flags.state.value.soundUri(7L))
            assertFalse(flags.state.value.isVibrationOff(7L))
            assertNull(viewModel.uiState.value.chatSoundUri)
            assertTrue(viewModel.uiState.value.chatVibration)
        }

    @Test
    fun `chat hidden preview and auto-reply toggles are stored per thread and exposed in state`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.chatHidePreview)
            assertTrue(viewModel.uiState.value.chatAutoReply)

            viewModel.setChatHidePreview(true)
            viewModel.setChatAutoReply(false)
            advanceUntilIdle()

            assertTrue(flags.state.value.hidesPreview(7L))
            assertTrue(flags.state.value.isAutoReplyOff(7L))
            assertTrue(viewModel.uiState.value.chatHidePreview)
            assertFalse(viewModel.uiState.value.chatAutoReply)

            viewModel.setChatHidePreview(false)
            viewModel.setChatAutoReply(true)
            advanceUntilIdle()

            assertFalse(flags.state.value.hidesPreview(7L))
            assertFalse(flags.state.value.isAutoReplyOff(7L))
            assertFalse(viewModel.uiState.value.chatHidePreview)
            assertTrue(viewModel.uiState.value.chatAutoReply)
        }

    @Test
    fun `opening chat remembers the first unread and marks the thread read`() =
        runTest {
            val readIncoming = message(1, MessageStatus.RECEIVED, outgoing = false)
            val unreadIncoming = message(2, MessageStatus.RECEIVED, outgoing = false).copy(isRead = false)
            val unreadLater = message(3, MessageStatus.RECEIVED, outgoing = false).copy(isRead = false)
            messages.setMessages(7L, listOf(readIncoming, unreadIncoming, unreadLater))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            assertEquals("sms-2", viewModel.uiState.value.firstUnreadKey)
            assertEquals(listOf(7L), conversations.readCalls)

            viewModel.open(threadId = 8L, address = "+79990003344", title = "Другой", contactId = null)
            advanceUntilIdle()
            assertNull(viewModel.uiState.value.firstUnreadKey)
        }

    @Test
    fun `reply prefixes the quoted original and clears after send`() =
        runTest {
            val original =
                Message(
                    id = 1L,
                    threadId = 7L,
                    address = "+79990001122",
                    body = "Привет\nКак дела",
                    timestampMillis = 1L,
                    direction = MessageDirection.INCOMING,
                    status = MessageStatus.RECEIVED,
                    isRead = true,
                )
            messages.setMessages(7L, listOf(original))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.startReply(original)
            assertEquals(original, viewModel.uiState.value.replyTo)
            viewModel.onDraftChange("Отлично")
            viewModel.send()
            advanceUntilIdle()

            assertEquals("> Привет\n> Как дела\nОтлично", sender.sent.single().body)
            assertNull(viewModel.uiState.value.replyTo)
            assertEquals("", viewModel.uiState.value.draft)
        }

    @Test
    fun `cancel reply and opening another chat drop the reply target`() =
        runTest {
            val original = message(1, MessageStatus.RECEIVED, outgoing = false)
            messages.setMessages(7L, listOf(original))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.startReply(original)
            viewModel.cancelReply()
            assertNull(viewModel.uiState.value.replyTo)

            viewModel.startReply(original)
            viewModel.open(threadId = 8L, address = "+79990003344", title = "Другой", contactId = null)
            assertNull(viewModel.uiState.value.replyTo)
        }

    @Test
    fun `locking a chat stores the lock and keeps the current chat open`() =
        runTest {
            messages.setMessages(7L, listOf(message(1, MessageStatus.SENT)))
            security.state.value = AppSecurity(appLockEnabled = true, pinHash = hashPin("1234"))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.setChatLocked(locked = true)
            advanceUntilIdle()

            assertTrue(flags.state.value.isLocked(7L))
            assertTrue(viewModel.uiState.value.lock.locked)
            assertTrue(viewModel.uiState.value.lock.unlocked)
            assertFalse(viewModel.uiState.value.lock.gateVisible)
            assertTrue(lockSession.isUnlocked(7L))
        }

    @Test
    fun `opening a locked chat gates content until unlock and defers mark read`() =
        runTest {
            messages.setMessages(7L, listOf(message(1, MessageStatus.RECEIVED, outgoing = false)))
            security.state.value = AppSecurity(appLockEnabled = true, pinHash = hashPin("1234"))
            flags.state.value = flags.state.value.copy(lockedThreadIds = setOf(7L))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.lock.ready)
            assertTrue(viewModel.uiState.value.lock.locked)
            assertFalse(viewModel.uiState.value.lock.unlocked)
            assertTrue(viewModel.uiState.value.lock.gateVisible)
            assertTrue(conversations.readCalls.isEmpty())

            viewModel.unlockChat()
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.lock.gateVisible)
            assertTrue(lockSession.isUnlocked(7L))
            assertEquals(listOf(7L), conversations.readCalls)
        }

    @Test
    fun `unlocking the locked list opens locked chats in the same session`() =
        runTest {
            security.state.value = AppSecurity(appLockEnabled = true, pinHash = hashPin("1234"))
            flags.state.value = flags.state.value.copy(lockedThreadIds = setOf(7L))
            lockSession.unlockLockedList()
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.lock.unlocked)
            assertFalse(viewModel.uiState.value.lock.gateVisible)
        }

    @Test
    fun `enableAppLockAndLock turns on app lock and locks the chat`() =
        runTest {
            messages.setMessages(7L, listOf(message(1, MessageStatus.SENT)))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.lock.appLockEnabled)

            viewModel.enableAppLockAndLock("1234")
            advanceUntilIdle()

            assertTrue(security.state.value.appLockEnabled)
            assertEquals(hashPin("1234"), security.state.value.pinHash)
            assertTrue(flags.state.value.isLocked(7L))
            assertTrue(viewModel.uiState.value.lock.locked)
            assertFalse(viewModel.uiState.value.lock.gateVisible)
        }

    @Test
    fun `removing the lock keeps the chat visible and clears the flag`() =
        runTest {
            messages.setMessages(7L, listOf(message(1, MessageStatus.SENT)))
            security.state.value = AppSecurity(appLockEnabled = true, pinHash = hashPin("1234"))
            flags.state.value = flags.state.value.copy(lockedThreadIds = setOf(7L))
            lockSession.unlock(7L)
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.setChatLocked(locked = false)
            advanceUntilIdle()

            assertFalse(flags.state.value.isLocked(7L))
            assertFalse(viewModel.uiState.value.lock.locked)
        }

    @Test
    fun `timed mute stores the moment and unmute clears both modes`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.muteChatFor(60L * 60L * 1000L)
            advanceUntilIdle()
            assertTrue(flags.state.value.isMuted(7L))
            assertTrue(viewModel.uiState.value.chatMuted)
            assertTrue(viewModel.uiState.value.chatMuteUntilMillis > System.currentTimeMillis())

            viewModel.setChatMuted(true)
            advanceUntilIdle()
            assertTrue(flags.state.value.isMuted(7L))
            assertEquals(0L, viewModel.uiState.value.chatMuteUntilMillis)

            viewModel.setChatMuted(false)
            advanceUntilIdle()
            assertFalse(flags.state.value.isMuted(7L))
            assertFalse(viewModel.uiState.value.chatMuted)
        }

    @Test
    fun `snooze hides the chat until the chosen time and wake brings it back`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            val until = System.currentTimeMillis() + 60L * 60L * 1000L
            viewModel.snoozeChatUntil(until)
            advanceUntilIdle()
            assertEquals(until, flags.state.value.snoozedUntilMillis[7L])
            assertEquals(until, viewModel.uiState.value.chatSnoozedUntilMillis)
            assertTrue(flags.state.value.isSnoozed(7L))

            viewModel.wakeChat()
            advanceUntilIdle()
            assertFalse(flags.state.value.isSnoozed(7L))
            assertEquals(0L, viewModel.uiState.value.chatSnoozedUntilMillis)
        }

    @Test
    fun `marking a chat as spam hides it in the spam folder`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.markAsSpam()
            advanceUntilIdle()

            assertTrue(spam.addresses.value.contains("+79990001122"))
        }

    @Test
    fun `per-chat auto-reply text overrides and clears in state and flags`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            assertEquals("", viewModel.uiState.value.chatAutoReplyText)

            viewModel.setChatAutoReplyText("  Я на встрече до 18:00  ")
            advanceUntilIdle()
            assertEquals("Я на встрече до 18:00", flags.state.value.autoReplyText(7L))
            assertEquals("Я на встрече до 18:00", viewModel.uiState.value.chatAutoReplyText)

            viewModel.setChatAutoReplyText("   ")
            advanceUntilIdle()
            assertNull(flags.state.value.autoReplyText(7L))
            assertEquals("", viewModel.uiState.value.chatAutoReplyText)
        }

    @Test
    fun `picked contact is attached as a vcard draft`() =
        runTest {
            contactCards.cards["content://contacts/data/7"] =
                ContactCard(displayName = "Анна", phones = listOf(ContactPhone("+79990001122", "CELL")))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Анна", contactId = 1L)
            advanceUntilIdle()

            viewModel.addContactVCard("content://contacts/data/7")
            advanceUntilIdle()

            val attachment =
                viewModel.uiState.value.attachments
                    .single()
            assertEquals("text/x-vcard", attachment.contentType)
            assertEquals("Анна.vcf", attachment.fileName)
            val text = attachment.data.toString(Charsets.UTF_8)
            assertTrue(text, text.contains("FN:Анна"))
            assertTrue(text, text.contains("TEL;TYPE=CELL:+79990001122"))
        }

    @Test
    fun `unknown contact reports attachment failure`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Анна", contactId = 1L)
            advanceUntilIdle()

            viewModel.addContactVCard("content://contacts/data/404")
            advanceUntilIdle()

            assertTrue(
                viewModel.uiState.value.attachments
                    .isEmpty(),
            )
            assertEquals(
                ChatEvent.AttachmentRejected(AttachmentRejectReason.FAILED),
                viewModel.uiState.value.event,
            )
        }

    @Test
    fun `togglePinned pins and unpins a message and reflects it in state`() =
        runTest {
            val target = message(2, MessageStatus.RECEIVED, outgoing = false)
            messages.setMessages(7L, listOf(target))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.togglePinned(target)
            advanceUntilIdle()
            assertEquals(listOf("sms-2"), pinned.state.value)
            assertEquals(listOf("sms-2"), viewModel.uiState.value.pinnedKeys)

            viewModel.togglePinned(target)
            advanceUntilIdle()
            assertTrue(pinned.state.value.isEmpty())
            assertTrue(
                viewModel.uiState.value.pinnedKeys
                    .isEmpty(),
            )
        }

    @Test
    fun `deleting a pinned message clears its pin`() =
        runTest {
            val target = message(3, MessageStatus.RECEIVED, outgoing = false)
            messages.setMessages(7L, listOf(target))
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.togglePinned(target)
            advanceUntilIdle()

            viewModel.deleteMessage(target)
            advanceUntilIdle()

            assertTrue(pinned.state.value.isEmpty())
            assertTrue(
                viewModel.uiState.value.pinnedKeys
                    .isEmpty(),
            )
        }

    @Test
    fun `voice attachment stores duration for chip label`() =
        runTest {
            val attachment = MmsAttachmentDraft("audio/mp4", "voice_1.m4a", byteArrayOf(1, 2, 3))
            attachmentLoader.results["content://voice/1"] = MmsAttachmentLoad.Loaded(attachment)
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            viewModel.addVoiceAttachment("content://voice/1", durationSeconds = 7)
            advanceUntilIdle()

            val stored =
                viewModel.uiState.value.attachments
                    .single()
            assertEquals(7, stored.durationSeconds)
            assertEquals("voice_1.m4a", stored.fileName)
        }

    @Test
    fun `system default sim resolves default label target`() =
        runTest {
            sims.sims = listOf(SimInfo(1, "Личная"), SimInfo(2, "Рабочая"))
            sims.systemDefaultSimId = 2
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()

            assertEquals(2, viewModel.uiState.value.defaultSimId)
        }

    @Test
    fun `canceled scheduled message can be restored`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            viewModel.open(threadId = 7L, address = "+79990001122", title = "Контакт", contactId = null)
            advanceUntilIdle()
            viewModel.onDraftChange("Позже")
            viewModel.scheduleDraftAt(System.currentTimeMillis() + 3_600_000L)
            advanceUntilIdle()
            val stored = scheduled.state.value.single()

            viewModel.cancelScheduled(stored.id)
            advanceUntilIdle()
            assertTrue(scheduled.state.value.isEmpty())

            viewModel.restoreScheduled(stored)
            advanceUntilIdle()
            assertEquals(listOf(stored), scheduled.state.value)
        }
}
