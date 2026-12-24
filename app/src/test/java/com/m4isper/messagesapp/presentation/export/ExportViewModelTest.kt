package com.m4isper.messagesapp.presentation.export

import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ExportViewModel =
        ExportViewModel(
            observeConversations = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
            buildBackupJson = BuildBackupJsonUseCase(conversations),
            buildBackupXml = BuildBackupXmlUseCase(conversations),
        )

    private fun TestScope.collectState(viewModel: ExportViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    private fun summary(
        threadId: Long,
        title: String,
        date: Long,
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title, contactId = null)),
        snippet = "Привет",
        dateMillis = date,
        unreadCount = 0,
        messageCount = 1,
    )

    @Test
    fun `selection toggles between all none and individual chats`() =
        runTest {
            conversations.conversations.value =
                listOf(summary(1L, "Анна", 200L), summary(2L, "Борис", 100L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(2, viewModel.uiState.value.conversations.size)
            assertTrue(viewModel.uiState.value.allSelected)
            assertTrue(viewModel.uiState.value.isSelected(1L))
            assertFalse(viewModel.uiState.value.selectionEmpty)

            viewModel.toggleThread(1L)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSelected(1L))
            assertTrue(viewModel.uiState.value.isSelected(2L))
            assertEquals(setOf(2L), viewModel.uiState.value.selectedIds)
            assertEquals(1, viewModel.uiState.value.selectedCount)

            viewModel.toggleAll()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.allSelected)

            viewModel.toggleAll()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.selectionEmpty)
            assertEquals(emptySet<Long>(), viewModel.uiState.value.selectedIds)
        }

    @Test
    fun `format switches and content uses the selected threads and requested format`() =
        runTest {
            conversations.conversations.value = listOf(summary(7L, "Анна", 100L))
            conversations.backupMessages =
                listOf(
                    BackupMessage(
                        address = "+79990000007",
                        body = "Привет",
                        timestampMillis = 1_700_000_000_000L,
                        outgoing = false,
                        read = true,
                        isMms = true,
                        attachments = listOf(BackupAttachment("image/jpeg", "a.jpg", "AQID")),
                    ),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setFormat(BackupFormat.SMS_BACKUP_XML)
            advanceUntilIdle()
            assertEquals(BackupFormat.SMS_BACKUP_XML, viewModel.uiState.value.format)

            val xml = viewModel.buildContent(setOf(7L), viewModel.uiState.value.format)
            assertTrue(xml.contains("<mms"))
            assertTrue(xml.contains("data=\"AQID\""))
            assertEquals(setOf(7L), conversations.requestedBackupThreads)

            val json = viewModel.buildContent(null, BackupFormat.JSON)
            assertTrue(json.contains("\"body\":\"Привет\""))
            assertEquals(null, conversations.requestedBackupThreads)
        }
}
