package com.m4isper.messagesapp.presentation.export

import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ExportFormat
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import com.m4isper.messagesapp.domain.usecase.BuildHtmlExportUseCase
import com.m4isper.messagesapp.domain.usecase.BuildTextExportUseCase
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
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    private val conversations = FakeConversationRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()

    private val textOptions =
        TextExportOptions(
            header = "Conversation export",
            exportedAtLabel = "Exported",
            outgoingLabel = "You",
            attachmentLabel = "Attachment:",
            fallbackTitle = "Unknown number",
            noMessagesLabel = "No messages",
            locale = Locale.ENGLISH,
            zone = ZoneOffset.UTC,
            timePattern = "HH:mm",
        )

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
            buildTextExport = BuildTextExportUseCase(conversations),
            buildHtmlExport = BuildHtmlExportUseCase(conversations),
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
                        threadId = 7L,
                    ),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setFormat(ExportFormat.SMS_BACKUP_XML)
            advanceUntilIdle()
            assertEquals(ExportFormat.SMS_BACKUP_XML, viewModel.uiState.value.format)

            val xml = viewModel.buildContent(setOf(7L), viewModel.uiState.value.format, textOptions)
            assertTrue(xml.contains("<mms"))
            assertTrue(xml.contains("data=\"AQID\""))
            assertEquals(setOf(7L), conversations.requestedBackupThreads)

            val json = viewModel.buildContent(null, ExportFormat.JSON, textOptions)
            assertTrue(json.contains("\"body\":\"Привет\""))
            assertEquals(null, conversations.requestedBackupThreads)
        }

    @Test
    fun `text format exports only selected chats with titles and messages`() =
        runTest {
            conversations.conversations.value =
                listOf(summary(7L, "Анна", 200L), summary(8L, "Борис", 100L))
            conversations.backupMessages =
                listOf(
                    BackupMessage(
                        address = "+79990000007",
                        body = "Привет",
                        timestampMillis = 1_700_000_000_000L,
                        outgoing = false,
                        read = true,
                        threadId = 7L,
                    ),
                    BackupMessage(
                        address = "+79990000008",
                        body = "Секрет",
                        timestampMillis = 1_700_000_100_000L,
                        outgoing = false,
                        read = true,
                        threadId = 8L,
                    ),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setFormat(ExportFormat.TEXT)
            advanceUntilIdle()
            assertEquals(ExportFormat.TEXT, viewModel.uiState.value.format)

            val selectedText = viewModel.buildContent(setOf(7L), ExportFormat.TEXT, textOptions)
            assertTrue(selectedText.contains("=== Анна ==="))
            assertTrue(selectedText.contains("] Анна: Привет"))
            assertFalse(selectedText.contains("Борис"))
            assertFalse(selectedText.contains("Секрет"))
            assertEquals(setOf(7L), conversations.requestedBackupThreads)

            val allText = viewModel.buildContent(null, ExportFormat.TEXT, textOptions)
            assertTrue(allText.indexOf("=== Анна ===") < allText.indexOf("=== Борис ==="))
            assertTrue(allText.contains("] Борис: Секрет"))
        }

    @Test
    fun `selectOnly preselects one chat and clears the all-chats default`() =
        runTest {
            conversations.conversations.value =
                listOf(summary(1L, "Анна", 300L), summary(2L, "Борис", 200L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.allSelected)

            viewModel.selectOnly(setOf(2L))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(setOf(2L), state.selectedIds)
            assertEquals(1, state.selectedCount)
            assertFalse(state.isSelected(1L))
            assertTrue(state.isSelected(2L))
            assertFalse(state.allSelected)
            assertFalse(state.selectionEmpty)
        }

    @Test
    fun `settings only export is available for json and resets on other formats`() =
        runTest {
            conversations.conversations.value = listOf(summary(7L, "Анна", 100L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setSettingsOnly(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.settingsOnly)

            val json = viewModel.buildContent(null, ExportFormat.JSON, textOptions, settingsOnly = true)
            assertTrue(json.contains("\"messages\":[]"))
            assertFalse(json.contains("Привет"))

            viewModel.setFormat(ExportFormat.TEXT)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.settingsOnly)

            viewModel.setSettingsOnly(true)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.settingsOnly)

            viewModel.setFormat(ExportFormat.JSON)
            viewModel.setSettingsOnly(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.settingsOnly)
        }

    @Test
    fun `query filters visible chats by title or address and keeps selection on all chats`() =
        runTest {
            conversations.conversations.value =
                listOf(summary(1L, "Анна", 300L), summary(2L, "Борис", 200L), summary(3L, "Аня", 100L))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setQuery("ан")
            advanceUntilIdle()
            assertEquals(
                listOf(1L, 3L),
                viewModel.uiState.value.visibleConversations
                    .map { it.threadId },
            )
            assertTrue(viewModel.uiState.value.allSelected)
            assertEquals(3, viewModel.uiState.value.selectedCount)

            viewModel.toggleThread(1L)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSelected(1L))
            assertTrue(viewModel.uiState.value.isSelected(3L))
            assertFalse(viewModel.uiState.value.allSelected)

            viewModel.setQuery("+79990002")
            advanceUntilIdle()
            assertEquals(
                listOf(2L),
                viewModel.uiState.value.visibleConversations
                    .map { it.threadId },
            )

            viewModel.setQuery("  ")
            advanceUntilIdle()
            assertEquals(
                listOf(1L, 2L, 3L),
                viewModel.uiState.value.visibleConversations
                    .map { it.threadId },
            )
        }

    @Test
    fun `html export builds a self-contained page with embedded photos`() =
        runTest {
            conversations.conversations.value = listOf(summary(1L, "Анна", 200L))
            conversations.backupMessages =
                listOf(
                    BackupMessage(
                        address = "+79990001122",
                        body = "Привет из HTML",
                        timestampMillis = 1_000L,
                        outgoing = false,
                        read = true,
                        isMms = true,
                        attachments = listOf(BackupAttachment("image/jpeg", "photo.jpg", "AQID")),
                        threadId = 1L,
                    ),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val html = viewModel.buildContent(setOf(1L), ExportFormat.HTML, textOptions)

            assertTrue(html.startsWith("<!DOCTYPE html>"))
            assertTrue(html.contains("Привет из HTML"))
            assertTrue(html.contains("data:image/jpeg;base64,AQID"))
            assertTrue(html.contains("photo.jpg"))
            assertFalse(html.contains("Контакты"))
        }
}
