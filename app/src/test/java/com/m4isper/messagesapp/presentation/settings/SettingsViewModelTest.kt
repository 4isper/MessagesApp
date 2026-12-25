package com.m4isper.messagesapp.presentation.settings

import com.m4isper.messagesapp.domain.backup.encryptBackup
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AutoBackupOutcome
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.usecase.AddTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.ChangeAppLockPinUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.RunAutoBackupUseCase
import com.m4isper.messagesapp.domain.usecase.SetAccentColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetAmoledBlackUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockBiometricsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupFolderUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupIntervalUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoBackupPasswordUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoCompressOldMmsPhotosUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoDeleteOtpUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoRetryFailedUseCase
import com.m4isper.messagesapp.domain.usecase.SetBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatTextSizeUseCase
import com.m4isper.messagesapp.domain.usecase.SetDefaultSimIdUseCase
import com.m4isper.messagesapp.domain.usecase.SetDynamicColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetHideNotificationPreviewsUseCase
import com.m4isper.messagesapp.domain.usecase.SetLockTimeoutUseCase
import com.m4isper.messagesapp.domain.usecase.SetMmsQualityUseCase
import com.m4isper.messagesapp.domain.usecase.SetNotificationsEnabledUseCase
import com.m4isper.messagesapp.domain.usecase.SetQuietHoursUseCase
import com.m4isper.messagesapp.domain.usecase.SetRetentionDaysUseCase
import com.m4isper.messagesapp.domain.usecase.SetSecureWindowUseCase
import com.m4isper.messagesapp.domain.usecase.SetSignatureUseCase
import com.m4isper.messagesapp.domain.usecase.SetSimNotificationUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeEndActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeStartActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetThemeModeUseCase
import com.m4isper.messagesapp.domain.usecase.SetUnreadReminderMinutesUseCase
import com.m4isper.messagesapp.testing.FakeAutoBackupStorage
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeSecurityStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSimRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val settings = FakeSettingsStore()
    private val security = FakeSecurityStore()
    private val flags = FakeFlagsStore()
    private val templates = FakeTemplatesStore()
    private val block = FakeBlockStore()
    private val conversations = FakeConversationRepository()
    private val autoBackupStorage = FakeAutoBackupStorage()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SettingsViewModel =
        SettingsViewModel(
            observeSettings = ObserveSettingsUseCase(settings),
            observeSecurity = ObserveSecurityUseCase(security),
            observeTemplates = ObserveTemplatesUseCase(templates),
            observeBlockedKeywords = ObserveBlockedKeywordsUseCase(block),
            setAppLockUseCase = SetAppLockUseCase(security, flags),
            setSecureWindowUseCase = SetSecureWindowUseCase(security),
            setAppLockBiometricsUseCase = SetAppLockBiometricsUseCase(security),
            changeAppLockPinUseCase = ChangeAppLockPinUseCase(security),
            setLockTimeoutUseCase = SetLockTimeoutUseCase(security),
            setHideNotificationPreviewsUseCase = SetHideNotificationPreviewsUseCase(security),
            setUnreadReminderMinutesUseCase = SetUnreadReminderMinutesUseCase(settings),
            setQuietHoursUseCase = SetQuietHoursUseCase(settings),
            setAutoReplyUseCase = SetAutoReplyUseCase(settings),
            setAutoRetryFailedUseCase = SetAutoRetryFailedUseCase(settings),
            setSignatureUseCase = SetSignatureUseCase(settings),
            setSimNotificationUseCase = SetSimNotificationUseCase(settings),
            addTemplateUseCase = AddTemplateUseCase(templates),
            removeTemplateUseCase = RemoveTemplateUseCase(templates),
            setBlockedKeywordsUseCase = SetBlockedKeywordsUseCase(block),
            buildBackupJsonUseCase = BuildBackupJsonUseCase(conversations),
            importBackupUseCase = ImportBackupUseCase(conversations),
            loadSims = LoadSimsUseCase(FakeSimRepository()),
            setThemeModeUseCase = SetThemeModeUseCase(settings),
            setDynamicColorUseCase = SetDynamicColorUseCase(settings),
            setAmoledBlackUseCase = SetAmoledBlackUseCase(settings),
            setAccentColorUseCase = SetAccentColorUseCase(settings),
            setNotificationsEnabledUseCase = SetNotificationsEnabledUseCase(settings),
            setDefaultSimIdUseCase = SetDefaultSimIdUseCase(settings),
            setSwipeStartActionUseCase = SetSwipeStartActionUseCase(settings),
            setSwipeEndActionUseCase = SetSwipeEndActionUseCase(settings),
            setChatTextSizeUseCase = SetChatTextSizeUseCase(settings),
            setMmsQualityUseCase = SetMmsQualityUseCase(settings),
            setAutoCompressOldMmsPhotosUseCase = SetAutoCompressOldMmsPhotosUseCase(settings),
            setRetentionDaysUseCase = SetRetentionDaysUseCase(settings),
            setAutoDeleteOtpUseCase = SetAutoDeleteOtpUseCase(settings),
            setAutoBackupIntervalUseCase = SetAutoBackupIntervalUseCase(settings),
            setAutoBackupFolderUseCase = SetAutoBackupFolderUseCase(settings),
            setAutoBackupPasswordUseCase = SetAutoBackupPasswordUseCase(settings),
            runAutoBackupUseCase = RunAutoBackupUseCase(settings, conversations, autoBackupStorage),
        )

    private fun TestScope.collectState(viewModel: SettingsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    @Test
    fun `app lock flow enables biometrics changes pin and clears everything on disable`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.enableAppLock("1234")
            advanceUntilIdle()
            assertTrue(security.state.value.appLockEnabled)
            assertEquals(hashPin("1234"), security.state.value.pinHash)

            viewModel.setAppLockBiometrics(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.security.appLockBiometrics)

            viewModel.changeAppLockPin(currentPin = "0000", newPin = "5678")
            advanceUntilIdle()
            assertEquals(hashPin("1234"), security.state.value.pinHash)

            viewModel.changeAppLockPin(currentPin = "1234", newPin = "5678")
            advanceUntilIdle()
            assertEquals(hashPin("5678"), security.state.value.pinHash)
            assertTrue(viewModel.uiState.value.security.appLockBiometrics)

            viewModel.disableAppLock()
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.security.appLockEnabled)
            assertFalse(viewModel.uiState.value.security.appLockBiometrics)
            assertEquals("", viewModel.uiState.value.security.pinHash)
        }

    @Test
    fun `reminder interval is saved through the view model and invalid values are ignored`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setUnreadReminderMinutes(15)
            advanceUntilIdle()
            assertEquals(15, viewModel.uiState.value.settings.unreadReminderMinutes)

            viewModel.setUnreadReminderMinutes(7)
            advanceUntilIdle()
            assertEquals(15, viewModel.uiState.value.settings.unreadReminderMinutes)

            viewModel.setUnreadReminderMinutes(0)
            advanceUntilIdle()
            assertEquals(0, viewModel.uiState.value.settings.unreadReminderMinutes)
        }

    @Test
    fun `backup json includes mms messages from the repository`() =
        runTest {
            conversations.backupMessages =
                listOf(
                    BackupMessage(
                        address = "+79990001122",
                        body = "Тема\nТекст MMS",
                        timestampMillis = 42L,
                        outgoing = false,
                        read = false,
                        isMms = true,
                    ),
                )
            val viewModel = createViewModel()

            val json = viewModel.backupJson()

            assertTrue(json.contains("\"mms\":true"))
            assertTrue(json.contains("Текст MMS"))
            assertTrue(json.contains("\"outgoing\":false"))
        }

    @Test
    fun `import backup reports summary and clears`() =
        runTest {
            conversations.importResult = ImportWriteResult(imported = 1, duplicates = 1, failed = 0)
            val viewModel = createViewModel()
            val json =
                """{"version":1,"messages":[
                  {"address":"+79990001122","body":"a","timestampMillis":5,"outgoing":false,"read":true},
                  {"address":"+79990001122","body":"b","timestampMillis":6,"outgoing":true,"read":true,"mms":true}
                ]}"""

            viewModel.importBackup(json)
            advanceUntilIdle()

            val result = requireNotNull(viewModel.importResult.value)
            assertEquals(BackupFormat.JSON, result.format)
            assertEquals(1, result.imported)
            assertEquals(1, result.duplicates)
            // MMS-строка без вложений теперь тоже импортируется, а не пропускается.
            assertEquals(0, result.skipped)
            assertEquals(2, conversations.importedMessages.size)

            viewModel.clearImportResult()
            assertNull(viewModel.importResult.value)
        }

    @Test
    fun `unrecognized backup file reports unrecognized result`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.importBackup("definitely not a backup")
            advanceUntilIdle()

            val result = requireNotNull(viewModel.importResult.value)
            assertFalse(result.recognized)
            assertNull(result.format)
            assertTrue(conversations.importedMessages.isEmpty())
        }

    @Test
    fun `lock timeout and notification previews are stored through security store`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setLockTimeout(300)
            advanceUntilIdle()
            assertEquals(300, viewModel.uiState.value.security.lockTimeoutSeconds)

            viewModel.setLockTimeout(42)
            advanceUntilIdle()
            assertEquals(0, viewModel.uiState.value.security.lockTimeoutSeconds)

            viewModel.setHideNotificationPreviews(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.security.hideNotificationPreviews)
            assertFalse(viewModel.uiState.value.security.secureWindow)

            viewModel.setSecureWindow(false)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.security.hideNotificationPreviews)
        }

    @Test
    fun `chat text size choice is saved in settings`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setChatTextSize(ChatTextSize.LARGE)
            advanceUntilIdle()

            assertEquals(ChatTextSize.LARGE, viewModel.uiState.value.settings.chatTextSize)
        }

    @Test
    fun `encrypted backup asks for password and imports only with the right one`() =
        runTest {
            val viewModel = createViewModel()
            val json =
                """{"version":1,"messages":[{"address":"+79990001122","body":"Секрет","timestampMillis":5,"outgoing":false,"read":true}]}"""
            val encrypted = encryptBackup(json, "1234")

            viewModel.importBackup(encrypted)
            advanceUntilIdle()
            assertTrue(requireNotNull(viewModel.importResult.value).passwordRequired)
            assertTrue(conversations.importedMessages.isEmpty())

            viewModel.clearImportResult()
            viewModel.importBackup(encrypted, password = "0000")
            advanceUntilIdle()
            assertTrue(requireNotNull(viewModel.importResult.value).wrongPassword)
            assertTrue(conversations.importedMessages.isEmpty())

            viewModel.clearImportResult()
            viewModel.importBackup(encrypted, password = "1234")
            advanceUntilIdle()
            val result = requireNotNull(viewModel.importResult.value)
            assertEquals(BackupFormat.JSON, result.format)
            assertEquals(1, result.imported)
            assertEquals("Секрет", conversations.importedMessages.single().body)
        }

    @Test
    fun `retention period and otp cleanup are saved in settings`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setRetentionDays(90)
            viewModel.setAutoDeleteOtp(true)
            advanceUntilIdle()

            assertEquals(90, viewModel.uiState.value.settings.retentionDays)
            assertTrue(viewModel.uiState.value.settings.autoDeleteOtp)

            viewModel.setRetentionDays(15)
            advanceUntilIdle()
            assertEquals(90, viewModel.uiState.value.settings.retentionDays)
        }

    @Test
    fun `auto backup interval and folder are saved and manual run writes json`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setAutoBackupInterval(7)
            viewModel.setAutoBackupFolder(" content://docs/tree/primary%3ADownload ")
            advanceUntilIdle()
            assertEquals(7, viewModel.uiState.value.settings.autoBackupIntervalDays)
            assertEquals("content://docs/tree/primary%3ADownload", viewModel.uiState.value.settings.autoBackupFolderUri)

            val outcome = viewModel.runAutoBackupNow()
            assertTrue(outcome is AutoBackupOutcome.Saved)
            assertEquals("content://docs/tree/primary%3ADownload", autoBackupStorage.saves.single().first)
            assertTrue(viewModel.uiState.value.settings.autoBackupLastAtMillis > 0L)

            viewModel.setAutoBackupPassword("секрет")
            advanceUntilIdle()
            val encrypted = viewModel.runAutoBackupNow()
            assertTrue(encrypted is AutoBackupOutcome.Saved)
            assertTrue(viewModel.uiState.value.settings.autoBackupPassword == "секрет")
            assertTrue(
                autoBackupStorage.saves
                    .last()
                    .third
                    .startsWith("MESSAGESAPP-ENC-V1:"),
            )

            autoBackupStorage.result = false
            assertEquals(AutoBackupOutcome.Failed, viewModel.runAutoBackupNow())
        }

    @Test
    fun `mms quality preset is saved`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()
            assertEquals(MmsQuality.STANDARD, viewModel.uiState.value.settings.mmsQuality)

            viewModel.setMmsQuality(MmsQuality.HIGH)
            advanceUntilIdle()
            assertEquals(MmsQuality.HIGH, settings.state.value.mmsQuality)
        }

    @Test
    fun `auto reply settings enable text and schedule window`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setAutoReplyEnabled(true)
            viewModel.setAutoReplyText("  Я за рулём  ")
            viewModel.setAutoReplyStart(9 * 60)
            viewModel.setAutoReplyEnd(18 * 60)
            advanceUntilIdle()
            val saved = viewModel.uiState.value.settings
            assertTrue(saved.autoReplyEnabled)
            assertEquals("Я за рулём", saved.autoReplyText)
            assertEquals(9 * 60, saved.autoReplyStartMinutes)
            assertEquals(18 * 60, saved.autoReplyEndMinutes)

            viewModel.setAutoReplyText("   ")
            advanceUntilIdle()
            assertEquals("", viewModel.uiState.value.settings.autoReplyText)
        }

    @Test
    fun `quiet hours can be enabled and their boundaries are clamped`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setQuietHoursEnabled(true)
            viewModel.setQuietHoursStart(23 * 60)
            viewModel.setQuietHoursEnd(7 * 60)
            advanceUntilIdle()

            val saved = viewModel.uiState.value.settings
            assertTrue(saved.quietHoursEnabled)
            assertEquals(23 * 60, saved.quietHoursStartMinutes)
            assertEquals(7 * 60, saved.quietHoursEndMinutes)

            viewModel.setQuietHoursStart(5000)
            advanceUntilIdle()
            assertEquals(1439, viewModel.uiState.value.settings.quietHoursStartMinutes)
        }

    @Test
    fun `auto retry toggle is saved in settings`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.settings.autoRetryFailed)
            viewModel.setAutoRetryFailed(false)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.settings.autoRetryFailed)

            viewModel.setAutoRetryFailed(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.settings.autoRetryFailed)
        }

    @Test
    fun `accent color is saved in settings`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertEquals(AccentColor.TEAL, viewModel.uiState.value.settings.accentColor)
            viewModel.setAccentColor(AccentColor.ROSE)
            advanceUntilIdle()
            assertEquals(AccentColor.ROSE, viewModel.uiState.value.settings.accentColor)
        }

    @Test
    fun `amoled black toggle is saved in settings`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.settings.amoledBlack)
            viewModel.setAmoledBlack(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.settings.amoledBlack)

            viewModel.setAmoledBlack(false)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.settings.amoledBlack)
        }

    @Test
    fun `template category is saved and template is removed by id`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.addTemplate("Привет, {name}", "Друзья")
            advanceUntilIdle()
            val saved =
                viewModel.uiState.value.templates
                    .single()
            assertEquals("Привет, {name}", saved.text)
            assertEquals("Друзья", saved.category)

            viewModel.removeTemplate(saved.id)
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.templates
                    .isEmpty(),
            )
        }

    @Test
    fun `auto compress old mms photos toggle is saved in settings`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.settings.autoCompressOldMmsPhotos)
            viewModel.setAutoCompressOldMmsPhotos(true)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.settings.autoCompressOldMmsPhotos)
        }

    @Test
    fun `quiet hours exceptions and contacts-only auto-reply persist through the view model`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setQuietHoursWeekendEnabled(true)
            viewModel.setQuietHoursWeekendStart(23 * 60 + 30)
            viewModel.setQuietHoursWeekendEnd(9 * 60)
            viewModel.setQuietHoursSkipImportant(true)
            viewModel.setAutoReplyContactsOnly(true)
            advanceUntilIdle()

            val saved = viewModel.uiState.value.settings
            assertTrue(saved.quietHoursWeekendEnabled)
            assertEquals(23 * 60 + 30, saved.quietHoursWeekendStartMinutes)
            assertEquals(9 * 60, saved.quietHoursWeekendEndMinutes)
            assertTrue(saved.quietHoursSkipImportant)
            assertTrue(saved.autoReplyContactsOnly)
            assertEquals(saved, settings.state.value)
        }

    @Test
    fun `message signature is saved through the view model`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setSignatureEnabled(true)
            viewModel.setSignatureText("  — Иван  ")
            advanceUntilIdle()
            val saved = viewModel.uiState.value.settings
            assertTrue(saved.signatureEnabled)
            assertEquals("— Иван", saved.signatureText)
        }

    @Test
    fun `per-sim notification sound and vibration are saved through the view model`() =
        runTest {
            val viewModel = createViewModel()
            collectState(viewModel)
            advanceUntilIdle()

            viewModel.setSimSound(1, "content://sound/sim1")
            viewModel.setSimVibration(2, false)
            advanceUntilIdle()
            val saved = viewModel.uiState.value.settings
            assertEquals(mapOf(1 to "content://sound/sim1"), saved.simSoundUris)
            assertEquals(setOf(2), saved.simVibrationOff)

            viewModel.setSimSound(1, null)
            viewModel.setSimVibration(2, true)
            advanceUntilIdle()
            assertTrue(
                viewModel.uiState.value.settings.simSoundUris
                    .isEmpty(),
            )
            assertTrue(
                viewModel.uiState.value.settings.simVibrationOff
                    .isEmpty(),
            )
        }
}
