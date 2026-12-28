package com.m4isper.messagesapp.presentation.storage

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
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
import com.m4isper.messagesapp.testing.FakeArchiveStore
import com.m4isper.messagesapp.testing.FakeAutoBackupHistoryStore
import com.m4isper.messagesapp.testing.FakeAutoBackupStorage
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StorageScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakeStorageRepository : StorageRepository {
        var usage =
            StorageUsage(
                smsCount = 3,
                mmsCount = 2,
                attachmentCount = 2,
                attachmentBytes = 5000L,
                photoCount = 2,
                photoBytes = 4000L,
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
                            photoCount = 2,
                            photoBytes = 4000L,
                        ),
                    ),
            )
        var compressedQuality: MmsQuality? = null
        var compressionResult = PhotoCompressionResult(compressed = 2, savedBytes = 2048L, failed = 0)
        var usageLoads = 0

        override suspend fun loadUsage(): StorageUsage {
            usageLoads++
            return usage
        }

        override suspend fun deleteAllMessages(): Boolean = true

        override suspend fun deleteMmsAttachments(): Boolean = true

        override suspend fun compressMmsPhotos(quality: MmsQuality): PhotoCompressionResult {
            compressedQuality = quality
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

    private fun setScreen(history: List<AutoBackupRecord> = emptyList()) {
        val historyStore = FakeAutoBackupHistoryStore().apply { state.value = history }
        val viewModel =
            StorageViewModel(
                observeConversations = ObserveConversationListUseCase(conversations, archive, block, flags, spam),
                observeSettings = ObserveSettingsUseCase(settings),
                observeBackupHistory = ObserveAutoBackupHistoryUseCase(historyStore),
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
        compose.setContent {
            MessagesAppTheme(dynamicColor = false) {
                StorageScreen(onBack = {}, showBackButton = true, viewModel = viewModel)
            }
        }
    }

    @Test
    fun `compress photos asks for confirmation and runs with the settings quality`() {
        conversations.conversations.value = listOf(summary(1L, "Анна"), summary(2L, "Борис"))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("storage_compress_photos").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("storage_compress_confirm").assertExists()

        compose.onNodeWithTag("storage_compress_cancel").performClick()
        compose.waitForIdle()
        assertNull(repository.compressedQuality)
        compose.onNodeWithTag("storage_compress_confirm").assertDoesNotExist()

        compose.onNodeWithTag("storage_compress_photos").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("storage_compress_confirm").performClick()
        compose.waitForIdle()

        assertEquals(settings.state.value.mmsQuality, repository.compressedQuality)
        assertEquals(2, repository.usageLoads)
        compose.onNodeWithTag("storage_compress_confirm").assertDoesNotExist()
    }

    @Test
    fun `per chat photo stats are shown for chats with photos`() {
        conversations.conversations.value = listOf(summary(1L, "Анна"), summary(2L, "Борис"))
        setScreen()
        compose.waitForIdle()

        compose.onNodeWithTag("storage_list").performScrollToNode(hasTestTag("storage_chat_photos_2"))
        compose.onNodeWithTag("storage_chat_photos_2").assertExists()
        compose.onNodeWithTag("storage_chat_photos_2").assertTextContains("Photos: 2", substring = true)
        compose.onNodeWithTag("storage_chat_photos_1").assertDoesNotExist()
    }

    @Test
    fun `backup history lists attempts and offers restore only for successful copies`() {
        setScreen(
            history =
                listOf(
                    AutoBackupRecord("messages-auto-backup-20261223-090000.json", 1_700_000_000_000L, 2048L),
                    AutoBackupRecord(
                        "messages-auto-backup-20261222-090000.json",
                        1_699_000_000_000L,
                        success = false,
                    ),
                ),
        )
        compose.waitForIdle()

        compose
            .onNodeWithTag("storage_list")
            .performScrollToNode(hasTestTag("backup_history_restore_messages-auto-backup-20261223-090000.json"))
        compose.waitForIdle()
        compose
            .onNodeWithTag("backup_history_restore_messages-auto-backup-20261223-090000.json")
            .assertExists()
            .assertIsDisplayed()
        compose
            .onNodeWithTag("backup_history_restore_messages-auto-backup-20261222-090000.json")
            .assertDoesNotExist()
    }
}
