package com.m4isper.messagesapp.presentation.settings

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.security.hashPin
import com.m4isper.messagesapp.domain.usecase.AddTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.ChangeAppLockPinUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveTemplateUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockBiometricsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetBlockedKeywordsUseCase
import com.m4isper.messagesapp.domain.usecase.SetDefaultSimIdUseCase
import com.m4isper.messagesapp.domain.usecase.SetDynamicColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetNotificationsEnabledUseCase
import com.m4isper.messagesapp.domain.usecase.SetSecureWindowUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeEndActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeStartActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetThemeModeUseCase
import com.m4isper.messagesapp.domain.usecase.SetUnreadReminderMinutesUseCase
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val settings = FakeSettingsStore()
    private val security = FakeSecurityStore()
    private val templates = FakeTemplatesStore()
    private val block = FakeBlockStore()
    private val conversations = FakeConversationRepository()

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
            setAppLockUseCase = SetAppLockUseCase(security),
            setSecureWindowUseCase = SetSecureWindowUseCase(security),
            setAppLockBiometricsUseCase = SetAppLockBiometricsUseCase(security),
            changeAppLockPinUseCase = ChangeAppLockPinUseCase(security),
            setUnreadReminderMinutesUseCase = SetUnreadReminderMinutesUseCase(settings),
            addTemplateUseCase = AddTemplateUseCase(templates),
            removeTemplateUseCase = RemoveTemplateUseCase(templates),
            setBlockedKeywordsUseCase = SetBlockedKeywordsUseCase(block),
            buildBackupJsonUseCase = BuildBackupJsonUseCase(conversations),
            loadSims = LoadSimsUseCase(FakeSimRepository()),
            setThemeModeUseCase = SetThemeModeUseCase(settings),
            setDynamicColorUseCase = SetDynamicColorUseCase(settings),
            setNotificationsEnabledUseCase = SetNotificationsEnabledUseCase(settings),
            setDefaultSimIdUseCase = SetDefaultSimIdUseCase(settings),
            setSwipeStartActionUseCase = SetSwipeStartActionUseCase(settings),
            setSwipeEndActionUseCase = SetSwipeEndActionUseCase(settings),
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
}
