package com.m4isper.messagesapp.presentation.storage

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.model.AutoBackupRestoreOutcome
import com.m4isper.messagesapp.domain.model.AutoBackupSnapshot
import com.m4isper.messagesapp.domain.model.AutoBackupState
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.domain.model.ThreadStorage
import com.m4isper.messagesapp.domain.repository.StorageRepository
import com.m4isper.messagesapp.domain.usecase.CompressMmsPhotosUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteAllMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMmsAttachmentsUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.LoadStorageUsageUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveAutoBackupHistoryUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.RestoreLatestAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeAutoBackupHistoryStore
import com.m4isper.messagesapp.testing.FakeAutoBackupStorage
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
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
class StorageViewModelTest {
    private class FakeStorageRepository : StorageRepository {
        var usage =
            StorageUsage(
                smsCount = 3,
                mmsCount = 1,
                attachmentCount = 2,
                attachmentBytes = 5000L,
                threads =
                    listOf(
                        ThreadStorage(
                            threadId = 1L,
                            smsCount = 2,
                            mmsCount = 1,
                            attachmentCount = 0,
                            attachmentBytes = 0L,
                        ),
                        ThreadStorage(
                            threadId = 2L,
                            smsCount = 1,
                            mmsCount = 1,
                            attachmentCount = 2,
                            attachmentBytes = 5000L,
                        ),
                    ),
            )
        var nextUsage: StorageUsage? = null
        var deleteAllResult = true
        var deleteAttachmentsResult = true
        var deletedAll = 0
        var deletedAttachments = 0
        var compressedQuality: MmsQuality? = null
        var compressionResult = PhotoCompressionResult()

        override suspend fun loadUsage(): StorageUsage = usage

        override suspend fun deleteAllMessages(): Boolean {
            deletedAll++
            nextUsage?.let {
                usage = it
                nextUsage = null
            }
            return deleteAllResult
        }

        override suspend fun deleteMmsAttachments(): Boolean {
            deletedAttachments++
            nextUsage?.let {
                usage = it
                nextUsage = null
            }
            return deleteAttachmentsResult
        }

        override suspend fun compressMmsPhotos(quality: MmsQuality): PhotoCompressionResult {
            compressedQuality = quality
            nextUsage?.let {
                usage = it
                nextUsage = null
            }
            return compressionResult
        }
    }

    private val conversations = FakeConversationRepository()
    private val repository = FakeStorageRepository()
    private val archive = FakeArchiveStore()
    private val block = FakeBlockStore()
    private val flags = FakeFlagsStore()
    private val spam = FakeSpamStore()
    private val settings = FakeSettingsStore()
    private val autoBackup = FakeAutoBackupStorage()
    private val backupHistory = FakeAutoBackupHistoryStore()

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
    ) = ConversationSummary(
        threadId = threadId,
        participants = listOf(Participant(address = "+7999000$threadId", displayName = title)),
        snippet = "Привет",
        dateMillis = 100L,
        unreadCount = 0,
        messageCount = 1,
    )

    private fun createViewModel(): StorageViewModel =
        StorageViewModel(
            observeConversations = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
            observeSettings = ObserveSettingsUseCase(settings),
            observeBackupHistory = ObserveAutoBackupHistoryUseCase(backupHistory),
            loadUsage = LoadStorageUsageUseCase(repository),
            deleteAllMessages = DeleteAllMessagesUseCase(repository),
            deleteMmsAttachments = DeleteMmsAttachmentsUseCase(repository),
            compressMmsPhotos = CompressMmsPhotosUseCase(repository),
            restoreLatestAutoBackup =
                RestoreLatestAutoBackupUseCase(
                    settings,
                    autoBackup,
                    ImportBackupUseCase(conversations),
                ),
        )

    private fun TestScope.collectState(viewModel: StorageViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    @Test
    fun `usage is loaded and chats are sorted by attachment size with resolved titles`() =
        runTest {
            conversations.conversations.value = listOf(summary(1L, "Анна"), summary(2L, "Борис"))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.loading)
            assertEquals(4, state.usage.messageCount)
            assertEquals(5000L, state.usage.attachmentBytes)
            assertEquals(listOf(2L, 1L), state.chats.map { it.threadId })
            assertEquals("Борис", state.chats.first().title)
            assertEquals(5000L, state.chats.first().attachmentBytes)
            assertEquals("Анна", state.chats.last().title)
        }

    @Test
    fun `deleting attachments refreshes usage and reports outcome`() =
        runTest {
            conversations.conversations.value = listOf(summary(1L, "Анна"))
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            repository.nextUsage =
                StorageUsage(
                    mmsCount = 1,
                    threads = listOf(ThreadStorage(threadId = 1L, mmsCount = 1)),
                )
            val ok = viewModel.deleteAttachments()
            advanceUntilIdle()

            assertTrue(ok)
            assertEquals(1, repository.deletedAttachments)
            assertEquals(0, viewModel.uiState.value.usage.attachmentCount)
            assertEquals(0L, viewModel.uiState.value.usage.attachmentBytes)

            repository.deleteAllResult = false
            assertFalse(viewModel.deleteAll())
            assertEquals(1, repository.deletedAll)
        }

    @Test
    fun `backup health reports overdue and failed states from settings`() =
        runTest {
            val day = 24L * 60L * 60L * 1000L
            val now = System.currentTimeMillis()
            settings.state.value =
                AppSettings(
                    autoBackupIntervalDays = AutoBackup.DAILY,
                    autoBackupFolderUri = "content://docs/tree/primary%3ADownload",
                    autoBackupLastAtMillis = now - 2 * day,
                    autoBackupLastBytes = 4096L,
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            assertEquals(AutoBackupState.OVERDUE, viewModel.uiState.value.backup.state)
            assertEquals(4096L, viewModel.uiState.value.backup.lastBytes)

            settings.state.value = settings.state.value.copy(autoBackupLastFailedAtMillis = now)
            advanceUntilIdle()
            assertEquals(AutoBackupState.FAILED, viewModel.uiState.value.backup.state)

            settings.state.value = AppSettings()
            advanceUntilIdle()
            assertEquals(AutoBackupState.OFF, viewModel.uiState.value.backup.state)
        }

    @Test
    fun `restore latest imports messages from the newest auto backup copy`() =
        runTest {
            settings.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            autoBackup.latest =
                AutoBackupSnapshot(
                    fileName = "messages-auto-backup-20261223-090507.json",
                    content =
                        buildBackupJson(
                            listOf(
                                BackupMessage(
                                    address = "+79990002233",
                                    body = "Из копии",
                                    timestampMillis = 1_000L,
                                    outgoing = false,
                                    read = true,
                                ),
                            ),
                            exportedAtMillis = 2_000L,
                        ),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val outcome = viewModel.restoreLatest()
            advanceUntilIdle()

            assertTrue(outcome is AutoBackupRestoreOutcome.Restored)
            assertEquals("content://docs/tree/primary%3ADownload", autoBackup.latestFolder)
            assertEquals(listOf("Из копии"), conversations.importedMessages.map { it.body })
        }

    @Test
    fun `compress photos uses settings quality reloads usage and returns the result`() =
        runTest {
            repository.compressionResult = PhotoCompressionResult(compressed = 2, savedBytes = 3000L, failed = 1)
            repository.nextUsage = repository.usage.copy(photoCount = 0, photoBytes = 0L)
            settings.state.value = settings.state.value.copy(mmsQuality = MmsQuality.ECONOMY)
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            val result = viewModel.compressPhotos()
            advanceUntilIdle()

            assertEquals(MmsQuality.ECONOMY, repository.compressedQuality)
            assertEquals(2, result.compressed)
            assertEquals(3000L, result.savedBytes)
            assertEquals(0, viewModel.uiState.value.usage.photoCount)
        }

    @Test
    fun `backup history is exposed and restore can target a chosen file`() =
        runTest {
            backupHistory.state.value =
                listOf(
                    AutoBackupRecord(
                        fileName = "messages-auto-backup-20261222-090507.json",
                        atMillis = 1_700_000_000_000L,
                        bytes = 2048L,
                    ),
                )
            settings.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            autoBackup.named["messages-auto-backup-20261222-090507.json"] =
                AutoBackupSnapshot(
                    fileName = "messages-auto-backup-20261222-090507.json",
                    content =
                        buildBackupJson(
                            listOf(
                                BackupMessage(
                                    address = "+79990002233",
                                    body = "Старая копия",
                                    timestampMillis = 1_000L,
                                    outgoing = false,
                                    read = true,
                                ),
                            ),
                            exportedAtMillis = 2_000L,
                        ),
                )
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(
                listOf("messages-auto-backup-20261222-090507.json"),
                viewModel.uiState.value.history
                    .map { it.fileName },
            )

            val outcome = viewModel.restoreLatest(fileName = "messages-auto-backup-20261222-090507.json")
            advanceUntilIdle()

            assertTrue(outcome is AutoBackupRestoreOutcome.Restored)
            assertEquals(listOf("Старая копия"), conversations.importedMessages.map { it.body })
        }
}
