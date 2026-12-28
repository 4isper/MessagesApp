package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.autoBackupFileName
import com.m4isper.messagesapp.domain.backup.decryptBackup
import com.m4isper.messagesapp.domain.backup.encryptBackup
import com.m4isper.messagesapp.domain.backup.isAutoBackupDue
import com.m4isper.messagesapp.domain.backup.isEncryptedBackup
import com.m4isper.messagesapp.domain.backup.latestAutoBackupFile
import com.m4isper.messagesapp.domain.backup.staleAutoBackupFiles
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.AutoBackup
import com.m4isper.messagesapp.domain.model.AutoBackupOutcome
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.model.AutoBackupRestoreOutcome
import com.m4isper.messagesapp.domain.model.AutoBackupSnapshot
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.repository.AutoBackupHistoryStore
import com.m4isper.messagesapp.domain.repository.AutoBackupStorage
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.RestoreLatestAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.RunAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupFolderUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupIntervalUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupPasswordUseCase
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class AutoBackupTest {
    private val now = Instant.parse("2026-12-23T09:05:07Z").toEpochMilli()
    private val day = 24L * 60L * 60L * 1000L
    private val savedName = autoBackupFileName(now)

    private data class SaveCall(
        val folderUri: String,
        val fileName: String,
        val content: String,
    )

    private class FakeStorage : AutoBackupStorage {
        val saves = mutableListOf<SaveCall>()
        val readFolders = mutableListOf<String>()
        var result = true
        var latest: AutoBackupSnapshot? = null
        val named = mutableMapOf<String, AutoBackupSnapshot>()

        override suspend fun save(
            folderUri: String,
            fileName: String,
            content: String,
        ): Boolean {
            if (result) saves += SaveCall(folderUri, fileName, content)
            return result
        }

        override suspend fun readLatest(folderUri: String): AutoBackupSnapshot? {
            readFolders += folderUri
            return latest
        }

        override suspend fun read(
            folderUri: String,
            fileName: String,
        ): AutoBackupSnapshot? {
            readFolders += folderUri
            return named[fileName]
        }
    }

    private class FakeHistory : AutoBackupHistoryStore {
        val records = mutableListOf<AutoBackupRecord>()

        override fun observeHistory(): Flow<List<AutoBackupRecord>> = MutableStateFlow(records.toList())

        override suspend fun record(record: AutoBackupRecord) {
            records += record
        }
    }

    private class FakeSettingsStore : SettingsStore {
        val state = MutableStateFlow(AppSettings())

        override fun observeSettings(): Flow<AppSettings> = state

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setDynamicColor(enabled: Boolean) = Unit

        override suspend fun setAmoledBlack(enabled: Boolean) = Unit

        override suspend fun setAccentColor(color: com.m4isper.messagesapp.domain.model.AccentColor) = Unit

        override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit

        override suspend fun setDefaultSimId(subscriptionId: Int?) = Unit

        override suspend fun setAppLanguage(language: String) = Unit

        override suspend fun setSwipeStartAction(action: SwipeAction) = Unit

        override suspend fun setSwipeEndAction(action: SwipeAction) = Unit

        override suspend fun setUnreadReminderMinutes(minutes: Int) = Unit

        override suspend fun setChatTextSize(size: ChatTextSize) = Unit

        override suspend fun setRetentionDays(days: Int) = Unit

        override suspend fun setAutoDeleteOtp(enabled: Boolean) = Unit

        override suspend fun setAutoBackupIntervalDays(days: Int) {
            state.value = state.value.copy(autoBackupIntervalDays = AutoBackup.normalizeInterval(days))
        }

        override suspend fun setAutoBackupFolderUri(uri: String) {
            state.value = state.value.copy(autoBackupFolderUri = uri)
        }

        override suspend fun setAutoBackupLastAtMillis(millis: Long) {
            state.value = state.value.copy(autoBackupLastAtMillis = millis)
        }

        override suspend fun setAutoBackupPassword(password: String) {
            state.value = state.value.copy(autoBackupPassword = password)
        }

        override suspend fun setAutoBackupLastFailedAtMillis(millis: Long) {
            state.value = state.value.copy(autoBackupLastFailedAtMillis = millis)
        }

        override suspend fun setAutoBackupLastBytes(bytes: Long) {
            state.value = state.value.copy(autoBackupLastBytes = bytes)
        }

        override suspend fun setQuietHoursEnabled(enabled: Boolean) = Unit

        override suspend fun setQuietHoursStart(minutes: Int) = Unit

        override suspend fun setQuietHoursEnd(minutes: Int) = Unit

        override suspend fun setMmsQuality(quality: MmsQuality) = Unit

        override suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean) = Unit

        override suspend fun setAutoReplyEnabled(enabled: Boolean) = Unit

        override suspend fun setAutoReplyText(text: String) = Unit

        override suspend fun setAutoReplyStart(minutes: Int) = Unit

        override suspend fun setAutoReplyEnd(minutes: Int) = Unit

        override suspend fun setQuietHoursWeekendEnabled(enabled: Boolean) = Unit

        override suspend fun setQuietHoursWeekendStart(minutes: Int) = Unit

        override suspend fun setQuietHoursWeekendEnd(minutes: Int) = Unit

        override suspend fun setQuietHoursSkipImportant(enabled: Boolean) = Unit

        override suspend fun setAutoReplyContactsOnly(enabled: Boolean) = Unit

        override suspend fun setSignatureEnabled(enabled: Boolean) = Unit

        override suspend fun setSignatureText(text: String) = Unit

        override suspend fun setSimSoundUri(
            subscriptionId: Int,
            uri: String?,
        ) = Unit

        override suspend fun setSimVibration(
            subscriptionId: Int,
            enabled: Boolean,
        ) = Unit

        override suspend fun setAutoRetryFailed(enabled: Boolean) = Unit
    }

    private class FakeRepository : ConversationRepository {
        var messages: List<BackupMessage> = emptyList()
        val imported = mutableListOf<BackupMessage>()

        override fun observeConversations(): Flow<List<ConversationSummary>> = emptyFlow()

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = messages

        override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult {
            imported += messages
            return ImportWriteResult(messages.size, 0, 0)
        }

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    @Test
    fun `file name is a sortable timestamp with the auto backup prefix`() {
        assertEquals(
            "messages-auto-backup-20261223-090507.json",
            autoBackupFileName(now, ZoneId.of("UTC")),
        )
    }

    @Test
    fun `rotation keeps the newest copies and never touches foreign files`() {
        val names =
            listOf(
                "messages-auto-backup-20260101-000000.json",
                "messages-auto-backup-20260102-000000.json",
                "messages-auto-backup-20260103-000000.json",
                "messages-auto-backup-20260104-000000.json",
                "messages-auto-backup-20260105-000000.json",
                "messages-auto-backup-20260106-000000.json",
                "messages-auto-backup-20260107-000000.json",
                "messages-backup.json",
                "notes.json",
            )

        assertEquals(
            listOf(
                "messages-auto-backup-20260101-000000.json",
                "messages-auto-backup-20260102-000000.json",
            ),
            staleAutoBackupFiles(names),
        )
    }

    @Test
    fun `rotation keeps everything when there are not enough copies yet`() {
        assertTrue(staleAutoBackupFiles(listOf("messages-auto-backup-20260101-000000.json")).isEmpty())
        assertTrue(staleAutoBackupFiles(emptyList()).isEmpty())
    }

    @Test
    fun `backup is due when never made or when the interval has elapsed`() {
        assertTrue(isAutoBackupDue(lastBackupAtMillis = 0L, intervalDays = AutoBackup.DAILY, nowMillis = now))
        assertFalse(isAutoBackupDue(now - day + 1L, AutoBackup.DAILY, now))
        assertTrue(isAutoBackupDue(now - day, AutoBackup.DAILY, now))
        assertTrue(isAutoBackupDue(now - 7 * day, AutoBackup.WEEKLY, now))
        assertFalse(isAutoBackupDue(now - 7 * day + 1L, AutoBackup.WEEKLY, now))
        assertFalse(isAutoBackupDue(0L, AutoBackup.OFF, now))
    }

    @Test
    fun `interval normalization keeps only supported values`() {
        assertEquals(listOf(0, 1, 7, 30), AutoBackup.INTERVAL_OPTIONS)
        AutoBackup.INTERVAL_OPTIONS.forEach { days ->
            assertEquals(days, AutoBackup.normalizeInterval(days))
        }
        assertEquals(AutoBackup.OFF, AutoBackup.normalizeInterval(3))
        assertEquals(AutoBackup.OFF, AutoBackup.normalizeInterval(-1))
    }

    @Test
    fun `run without a folder reports disabled and writes nothing`() =
        runTest {
            val store = FakeSettingsStore()
            val storage = FakeStorage()
            val useCase = RunAutoBackupUseCase(store, FakeRepository(), storage) { now }

            assertEquals(AutoBackupOutcome.Disabled, useCase(force = true))
            assertTrue(storage.saves.isEmpty())
        }

    @Test
    fun `run with interval off reports disabled unless forced`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            val storage = FakeStorage()
            val useCase = RunAutoBackupUseCase(store, FakeRepository(), storage) { now }

            assertEquals(AutoBackupOutcome.Disabled, useCase())
            assertTrue(storage.saves.isEmpty())

            val forced = useCase(force = true)
            assertEquals(AutoBackupOutcome.Saved(savedName), forced)
            assertEquals(now, store.state.value.autoBackupLastAtMillis)
        }

    @Test
    fun `run before the interval reports not due`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupIntervalDays(AutoBackup.WEEKLY)
            store.setAutoBackupLastAtMillis(now - day)
            val storage = FakeStorage()
            val useCase = RunAutoBackupUseCase(store, FakeRepository(), storage) { now }

            assertEquals(AutoBackupOutcome.NotDue, useCase())
            assertTrue(storage.saves.isEmpty())
        }

    @Test
    fun `run when due saves json to the folder and remembers the time`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupIntervalDays(AutoBackup.DAILY)
            store.setAutoBackupLastAtMillis(now - day)
            val repository = FakeRepository()
            repository.messages =
                listOf(
                    BackupMessage(
                        address = "+79990001122",
                        body = "Привет из копии",
                        timestampMillis = now - 1_000L,
                        outgoing = true,
                        read = true,
                    ),
                )
            val storage = FakeStorage()
            val useCase = RunAutoBackupUseCase(store, repository, storage) { now }

            assertEquals(AutoBackupOutcome.Saved(savedName), useCase())

            val save = storage.saves.single()
            assertEquals("content://docs/tree/primary%3ADownload", save.folderUri)
            assertEquals(savedName, save.fileName)
            assertTrue(save.content.contains("Привет из копии"))
            assertEquals(now, store.state.value.autoBackupLastAtMillis)
        }

    @Test
    fun `failed write reports failure and keeps the previous backup time`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupIntervalDays(AutoBackup.DAILY)
            val lastAt = now - 2 * day
            store.setAutoBackupLastAtMillis(lastAt)
            val storage = FakeStorage().apply { result = false }
            val useCase = RunAutoBackupUseCase(store, FakeRepository(), storage) { now }

            assertEquals(AutoBackupOutcome.Failed, useCase())
            assertEquals(lastAt, store.state.value.autoBackupLastAtMillis)
        }

    @Test
    fun `saved copy is encrypted with the configured backup password`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupIntervalDays(AutoBackup.DAILY)
            SetAutoBackupPasswordUseCase(store)("секрет")
            val repository =
                FakeRepository().apply {
                    messages =
                        listOf(
                            BackupMessage(
                                address = "+79990001122",
                                body = "Приватный текст",
                                timestampMillis = now - 1_000L,
                                outgoing = false,
                                read = false,
                            ),
                        )
                }
            val storage = FakeStorage()
            val useCase = RunAutoBackupUseCase(store, repository, storage) { now }

            assertEquals(AutoBackupOutcome.Saved(savedName), useCase())

            val content = storage.saves.single().content
            assertTrue(isEncryptedBackup(content))
            val decrypted = decryptBackup(content, "секрет")
            assertTrue(decrypted != null && decrypted.contains("Приватный текст"))
            assertEquals(null, decryptBackup(content, "неверный"))
        }

    @Test
    fun `failed attempt is remembered and the next success records size and clears failure`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupIntervalDays(AutoBackup.DAILY)
            val storage = FakeStorage().apply { result = false }
            val useCase = RunAutoBackupUseCase(store, FakeRepository(), storage) { now }

            assertEquals(AutoBackupOutcome.Failed, useCase())
            assertEquals(now, store.state.value.autoBackupLastFailedAtMillis)
            assertEquals(0L, store.state.value.autoBackupLastAtMillis)

            storage.result = true
            assertEquals(AutoBackupOutcome.Saved(savedName), useCase(force = true))
            assertEquals(0L, store.state.value.autoBackupLastFailedAtMillis)
            assertEquals(now, store.state.value.autoBackupLastAtMillis)
            assertEquals(
                storage.saves
                    .single()
                    .content
                    .toByteArray(Charsets.UTF_8)
                    .size
                    .toLong(),
                store.state.value.autoBackupLastBytes,
            )
        }

    @Test
    fun `setter use cases normalize the interval and trim the folder`() =
        runTest {
            val store = FakeSettingsStore()
            val setInterval = SetAutoBackupIntervalUseCase(store)
            val setFolder = SetAutoBackupFolderUseCase(store)

            setInterval(AutoBackup.MONTHLY)
            assertEquals(AutoBackup.MONTHLY, store.observeSettings().first().autoBackupIntervalDays)

            setInterval(5)
            assertEquals(AutoBackup.OFF, store.observeSettings().first().autoBackupIntervalDays)

            setFolder("  content://docs/tree/primary%3ADownload  ")
            assertEquals("content://docs/tree/primary%3ADownload", store.observeSettings().first().autoBackupFolderUri)
        }

    @Test
    fun `latest auto backup picks the newest copy by file name`() {
        val names =
            listOf(
                "messages-auto-backup-20261221-090000.json",
                "notes.json",
                "messages-auto-backup-20261223-090507.json",
                "messages-backup.json",
            )

        assertEquals("messages-auto-backup-20261223-090507.json", latestAutoBackupFile(names))
        assertEquals(null, latestAutoBackupFile(listOf("notes.json")))
    }

    @Test
    fun `restore without a folder or copies reports no backup`() =
        runTest {
            val store = FakeSettingsStore()
            val storage = FakeStorage()
            val repository = FakeRepository()
            val useCase = RestoreLatestAutoBackupUseCase(store, storage, ImportBackupUseCase(repository))

            assertEquals(AutoBackupRestoreOutcome.NoBackup, useCase())
            assertTrue(storage.readFolders.isEmpty())

            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            assertEquals(AutoBackupRestoreOutcome.NoBackup, useCase())
            assertEquals(listOf("content://docs/tree/primary%3ADownload"), storage.readFolders)
        }

    @Test
    fun `restore imports messages from a plain latest copy`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            val repository = FakeRepository()
            val json =
                buildBackupJson(
                    listOf(
                        BackupMessage(
                            address = "+79990001122",
                            body = "Из автокопии",
                            timestampMillis = now - 1_000L,
                            outgoing = false,
                            read = true,
                        ),
                    ),
                    now,
                )
            val storage =
                FakeStorage().apply {
                    latest = AutoBackupSnapshot("messages-auto-backup-20261223-090507.json", json)
                }
            val useCase = RestoreLatestAutoBackupUseCase(store, storage, ImportBackupUseCase(repository))

            val restored = useCase() as AutoBackupRestoreOutcome.Restored

            assertEquals("messages-auto-backup-20261223-090507.json", restored.fileName)
            assertEquals(1, restored.result.imported)
            assertEquals(listOf("Из автокопии"), repository.imported.map { it.body })
        }

    @Test
    fun `encrypted latest copy asks for a password and rejects a wrong one`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            val repository = FakeRepository()
            val json =
                buildBackupJson(
                    listOf(
                        BackupMessage(
                            address = "+79990001122",
                            body = "Секрет",
                            timestampMillis = now - 1_000L,
                            outgoing = true,
                            read = true,
                        ),
                    ),
                    now,
                )
            val storage =
                FakeStorage().apply {
                    latest =
                        AutoBackupSnapshot(
                            "messages-auto-backup-20261223-090507.json",
                            encryptBackup(json, "секрет"),
                        )
                }
            val useCase = RestoreLatestAutoBackupUseCase(store, storage, ImportBackupUseCase(repository))

            assertEquals(
                AutoBackupRestoreOutcome.PasswordRequired("messages-auto-backup-20261223-090507.json"),
                useCase(),
            )
            assertEquals(
                AutoBackupRestoreOutcome.WrongPassword("messages-auto-backup-20261223-090507.json"),
                useCase("неверный"),
            )
            assertTrue(repository.imported.isEmpty())

            val restored = useCase("секрет") as AutoBackupRestoreOutcome.Restored
            assertEquals(listOf("Секрет"), repository.imported.map { it.body })
        }

    @Test
    fun `unrecognized latest copy reports failure`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            val storage =
                FakeStorage().apply {
                    latest = AutoBackupSnapshot("messages-auto-backup-20261223-090507.json", "не бэкап")
                }
            val useCase = RestoreLatestAutoBackupUseCase(store, storage, ImportBackupUseCase(FakeRepository()))

            assertEquals(
                AutoBackupRestoreOutcome.Failed("messages-auto-backup-20261223-090507.json"),
                useCase(),
            )
        }

    @Test
    fun `auto backup records successful and failed attempts in history`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            store.setAutoBackupIntervalDays(AutoBackup.DAILY)
            val storage = FakeStorage()
            val history = FakeHistory()
            val useCase =
                RunAutoBackupUseCase(store, FakeRepository(), storage, preferences = null, history = history) { now }

            assertEquals(AutoBackupOutcome.Saved(savedName), useCase())
            val record = history.records.single()
            assertEquals(savedName, record.fileName)
            assertEquals(now, record.atMillis)
            assertTrue(record.success)
            assertTrue(record.bytes > 0L)

            storage.result = false
            assertEquals(AutoBackupOutcome.Failed, useCase(force = true))
            assertEquals(2, history.records.size)
            assertFalse(history.records.last().success)
            assertEquals(0L, history.records.last().bytes)
        }

    @Test
    fun `restore can pick a specific backup file by name from history`() =
        runTest {
            val store = FakeSettingsStore()
            store.setAutoBackupFolderUri("content://docs/tree/primary%3ADownload")
            val repository = FakeRepository()
            val oldJson =
                buildBackupJson(
                    listOf(
                        BackupMessage(
                            address = "+79990001122",
                            body = "Старая копия",
                            timestampMillis = now - 5_000L,
                            outgoing = false,
                            read = true,
                        ),
                    ),
                    now - 5_000L,
                )
            val storage =
                FakeStorage().apply {
                    latest =
                        AutoBackupSnapshot(
                            "messages-auto-backup-20261223-090507.json",
                            buildBackupJson(emptyList(), now),
                        )
                    named["messages-auto-backup-20261222-090507.json"] =
                        AutoBackupSnapshot(
                            "messages-auto-backup-20261222-090507.json",
                            oldJson,
                        )
                }
            val useCase = RestoreLatestAutoBackupUseCase(store, storage, ImportBackupUseCase(repository))

            val restored =
                useCase(fileName = "messages-auto-backup-20261222-090507.json") as AutoBackupRestoreOutcome.Restored

            assertEquals("messages-auto-backup-20261222-090507.json", restored.fileName)
            assertEquals(listOf("Старая копия"), repository.imported.map { it.body })
            assertTrue(storage.readFolders.all { it == "content://docs/tree/primary%3ADownload" })
        }
}
