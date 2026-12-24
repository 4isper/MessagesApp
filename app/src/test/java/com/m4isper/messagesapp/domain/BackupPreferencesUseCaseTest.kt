package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.usecase.ApplyBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.CollectBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import com.m4isper.messagesapp.testing.FakeArchiveRulesStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeTemplatesStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPreferencesUseCaseTest {
    private val settings = FakeSettingsStore()
    private val templates = FakeTemplatesStore()
    private val spam = FakeSpamStore()
    private val archiveRules = FakeArchiveRulesStore()
    private val block = FakeBlockStore()

    private fun expectedPreferences(): BackupPreferences =
        BackupPreferences(
            themeMode = ThemeMode.DARK,
            dynamicColor = false,
            amoledBlack = true,
            accentColor = AccentColor.GREEN,
            notificationsEnabled = false,
            swipeStartAction = SwipeAction.MARK_READ,
            swipeEndAction = SwipeAction.PIN,
            unreadReminderMinutes = 30,
            chatTextSize = ChatTextSize.LARGE,
            retentionDays = 30,
            autoDeleteOtp = true,
            quietHoursEnabled = true,
            quietHoursStartMinutes = 23 * 60,
            quietHoursEndMinutes = 7 * 60,
            mmsQuality = MmsQuality.ECONOMY,
            autoReplyEnabled = true,
            autoReplyText = "На связи позже",
            autoReplyStartMinutes = 9 * 60,
            autoReplyEndMinutes = 18 * 60,
            autoRetryFailed = false,
            templates = listOf(MessageTemplate(id = "t1", text = "Привет, {name}", category = "Друзья")),
            spamRules = SpamRules(filterUnknownSenders = true, keywords = setOf("кредит"), patterns = setOf("900")),
            archiveRules = ArchiveRules(keywords = setOf("акция"), patterns = setOf("+7999*")),
            blockedKeywords = setOf("стоп"),
        )

    @Test
    fun `collect gathers settings templates and local rules`() =
        runTest {
            val preferences = expectedPreferences()
            settings.state.value =
                settings.state.value.copy(
                    themeMode = preferences.themeMode,
                    dynamicColor = preferences.dynamicColor,
                    amoledBlack = preferences.amoledBlack,
                    accentColor = preferences.accentColor,
                    notificationsEnabled = preferences.notificationsEnabled,
                    swipeStartAction = preferences.swipeStartAction,
                    swipeEndAction = preferences.swipeEndAction,
                    unreadReminderMinutes = preferences.unreadReminderMinutes,
                    chatTextSize = preferences.chatTextSize,
                    retentionDays = preferences.retentionDays,
                    autoDeleteOtp = preferences.autoDeleteOtp,
                    quietHoursEnabled = preferences.quietHoursEnabled,
                    quietHoursStartMinutes = preferences.quietHoursStartMinutes,
                    quietHoursEndMinutes = preferences.quietHoursEndMinutes,
                    mmsQuality = preferences.mmsQuality,
                    autoReplyEnabled = preferences.autoReplyEnabled,
                    autoReplyText = preferences.autoReplyText,
                    autoReplyStartMinutes = preferences.autoReplyStartMinutes,
                    autoReplyEndMinutes = preferences.autoReplyEndMinutes,
                    autoRetryFailed = preferences.autoRetryFailed,
                )
            templates.state.value = preferences.templates
            spam.rules.value = preferences.spamRules
            archiveRules.state.value = preferences.archiveRules
            block.keywords.value = preferences.blockedKeywords

            val collected = CollectBackupPreferencesUseCase(settings, templates, spam, archiveRules, block)()

            assertEquals(preferences, collected)
        }

    @Test
    fun `apply restores settings adds missing templates and replaces rules`() =
        runTest {
            val preferences = expectedPreferences()
            templates.state.value = listOf(MessageTemplate(id = "old", text = "Привет, {name}", category = "Друзья"))

            ApplyBackupPreferencesUseCase(settings, templates, spam, archiveRules, block)(preferences)

            val restored = settings.state.value
            assertEquals(preferences.themeMode, restored.themeMode)
            assertEquals(preferences.accentColor, restored.accentColor)
            assertEquals(preferences.swipeEndAction, restored.swipeEndAction)
            assertEquals(preferences.unreadReminderMinutes, restored.unreadReminderMinutes)
            assertEquals(preferences.chatTextSize, restored.chatTextSize)
            assertEquals(preferences.retentionDays, restored.retentionDays)
            assertEquals(preferences.quietHoursEnabled, restored.quietHoursEnabled)
            assertEquals(preferences.quietHoursEndMinutes, restored.quietHoursEndMinutes)
            assertEquals(preferences.mmsQuality, restored.mmsQuality)
            assertEquals(preferences.autoReplyText, restored.autoReplyText)
            assertEquals(preferences.autoRetryFailed, restored.autoRetryFailed)
            assertEquals(1, templates.state.value.size)
            assertEquals(preferences.spamRules, spam.rules.value)
            assertEquals(preferences.archiveRules, archiveRules.state.value)
            assertEquals(preferences.blockedKeywords, block.keywords.value)
        }

    @Test
    fun `import restores preferences from a json backup and reports it`() =
        runTest {
            val repository = FakeConversationRepository()
            val apply = ApplyBackupPreferencesUseCase(settings, templates, spam, archiveRules, block)
            val useCase = ImportBackupUseCase(repository, apply)
            val json = buildBackupJson(emptyList(), 1_000L, expectedPreferences())

            val result = useCase(json)

            assertTrue(result.preferencesRestored)
            assertEquals(ThemeMode.DARK, settings.state.value.themeMode)
            assertEquals(setOf("стоп"), block.keywords.value)
        }

    @Test
    fun `import without preferences leaves settings untouched and reports no restore`() =
        runTest {
            val apply = ApplyBackupPreferencesUseCase(settings, templates, spam, archiveRules, block)
            val useCase = ImportBackupUseCase(FakeConversationRepository(), apply)
            val json = buildBackupJson(emptyList(), 1_000L, preferences = null)

            val result = useCase(json)

            assertEquals(false, result.preferencesRestored)
            assertEquals(ThemeMode.SYSTEM, settings.state.value.themeMode)
            assertEquals(emptySet<String>(), block.keywords.value)
        }
}
