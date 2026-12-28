package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.BackupChatStyle
import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.usecase.ApplyBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.CollectBackupPreferencesUseCase
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import com.m4isper.messagesapp.testing.FakeArchiveRulesStore
import com.m4isper.messagesapp.testing.FakeBlockStore
import com.m4isper.messagesapp.testing.FakeChatFolderStore
import com.m4isper.messagesapp.testing.FakeConversationRepository
import com.m4isper.messagesapp.testing.FakeCustomizationStore
import com.m4isper.messagesapp.testing.FakeFlagsStore
import com.m4isper.messagesapp.testing.FakeForwardRulesStore
import com.m4isper.messagesapp.testing.FakeSettingsStore
import com.m4isper.messagesapp.testing.FakeSpamStore
import com.m4isper.messagesapp.testing.FakeTemplatesStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPreferencesUseCaseTest {
    private val settings = FakeSettingsStore()
    private val templates = FakeTemplatesStore()
    private val spam = FakeSpamStore()
    private val archiveRules = FakeArchiveRulesStore()
    private val block = FakeBlockStore()
    private val forwardRules = FakeForwardRulesStore()
    private val chatFolders = FakeChatFolderStore()
    private val flags = FakeFlagsStore()
    private val customizations = FakeCustomizationStore()
    private val repository = FakeConversationRepository()

    private val conversation =
        ConversationSummary(
            threadId = 7L,
            participants = listOf(Participant(address = "+79990001122")),
            snippet = "Привет",
            dateMillis = 1_000L,
            unreadCount = 0,
            messageCount = 1,
        )

    private fun collectUseCase(): CollectBackupPreferencesUseCase =
        CollectBackupPreferencesUseCase(
            settingsStore = settings,
            templatesStore = templates,
            spamStore = spam,
            archiveRulesStore = archiveRules,
            blockStore = block,
            forwardRulesStore = forwardRules,
            chatFolderStore = chatFolders,
            flagsStore = flags,
            customizationStore = customizations,
            conversations = repository,
        )

    private fun applyUseCase(): ApplyBackupPreferencesUseCase =
        ApplyBackupPreferencesUseCase(
            settingsStore = settings,
            templatesStore = templates,
            spamStore = spam,
            archiveRulesStore = archiveRules,
            blockStore = block,
            forwardRulesStore = forwardRules,
            chatFolderStore = chatFolders,
            flagsStore = flags,
            customizationStore = customizations,
            conversationsRepository = repository,
        )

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
            autoCompressOldMmsPhotos = true,
            autoReplyEnabled = true,
            autoReplyText = "На связи позже",
            autoReplyStartMinutes = 9 * 60,
            autoReplyEndMinutes = 18 * 60,
            autoRetryFailed = false,
            templates = listOf(MessageTemplate(id = "t1", text = "Привет, {name}", category = "Друзья")),
            spamRules = SpamRules(filterUnknownSenders = true, keywords = setOf("кредит"), patterns = setOf("900")),
            archiveRules = ArchiveRules(keywords = setOf("акция"), patterns = setOf("+7999*")),
            blockedKeywords = setOf("стоп"),
            forwardRules =
                listOf(
                    ForwardRule(
                        id = "r1",
                        sourcePattern = "+7999*",
                        keyword = "код",
                        target = "+79990005555",
                        enabled = false,
                        simChoice = ForwardSimChoice.DEFAULT,
                    ),
                ),
            chatFolders = listOf(ChatFolder("f1", "Семья")),
            chatStyles =
                listOf(
                    BackupChatStyle(
                        address = "+79990001122",
                        title = "Анна",
                        note = "Заметка",
                        colorIndex = 2,
                        pinned = true,
                        muted = true,
                        soundUri = "content://media/ringtone/1",
                        vibrationOff = true,
                        autoReplyOff = true,
                        hidePreview = true,
                        folder = "Семья",
                    ),
                ),
        )

    private suspend fun seedExpected(preferences: BackupPreferences) {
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
                autoCompressOldMmsPhotos = preferences.autoCompressOldMmsPhotos,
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
        forwardRules.state.value = ForwardRules(preferences.forwardRules)
        repository.conversations.value = listOf(conversation)
        chatFolders.setFolders(ChatFolders(folders = preferences.chatFolders, assignments = mapOf(7L to "f1")))
        val style = preferences.chatStyles.single()
        customizations.setCustomization(7L, ConversationCustomization(style.title, style.note, style.colorIndex))
        flags.setPinned(7L, style.pinned)
        flags.setMuted(7L, style.muted)
        flags.setSoundUri(7L, style.soundUri)
        flags.setVibration(7L, !style.vibrationOff)
        flags.setAutoReply(7L, enabled = !style.autoReplyOff)
        flags.setHidePreview(7L, style.hidePreview)
    }

    @Test
    fun `collect gathers settings templates rules folders and chat styles`() =
        runTest {
            val preferences = expectedPreferences()
            seedExpected(preferences)

            val collected = collectUseCase()()

            assertEquals(preferences, collected)
        }

    @Test
    fun `apply restores settings rules folders and reapplies chat styles to matching threads`() =
        runTest {
            val preferences = expectedPreferences()
            repository.conversations.value = listOf(conversation)
            templates.state.value = listOf(MessageTemplate(id = "old", text = "Привет, {name}", category = "Друзья"))

            applyUseCase()(preferences)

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
            assertTrue(restored.autoCompressOldMmsPhotos)
            assertEquals(preferences.autoReplyText, restored.autoReplyText)
            assertEquals(preferences.autoRetryFailed, restored.autoRetryFailed)
            assertEquals(1, templates.state.value.size)
            assertEquals(preferences.spamRules, spam.rules.value)
            assertEquals(preferences.archiveRules, archiveRules.state.value)
            assertEquals(preferences.blockedKeywords, block.keywords.value)
            assertEquals(preferences.forwardRules, forwardRules.state.value.rules)
            val folders = chatFolders.state.value
            val family = folders.folders.single { it.name == "Семья" }
            assertEquals(family.id, folders.assignments[7L])
            assertEquals(ConversationCustomization("Анна", "Заметка", 2), customizations.state.value[7L])
            val restoredFlags = flags.state.value
            assertTrue(restoredFlags.isPinned(7L))
            assertTrue(restoredFlags.isMuted(7L))
            assertEquals("content://media/ringtone/1", restoredFlags.soundUri(7L))
            assertTrue(restoredFlags.isVibrationOff(7L))
            assertTrue(restoredFlags.isAutoReplyOff(7L))
            assertTrue(restoredFlags.hidesPreview(7L))
        }

    @Test
    fun `import restores preferences from a json backup and reports it`() =
        runTest {
            repository.conversations.value = listOf(conversation)
            val useCase = ImportBackupUseCase(repository, applyUseCase())
            val json = buildBackupJson(emptyList(), 1_000L, expectedPreferences())

            val result = useCase(json)

            assertTrue(result.preferencesRestored)
            assertEquals(ThemeMode.DARK, settings.state.value.themeMode)
            assertEquals(setOf("стоп"), block.keywords.value)
            assertEquals(preferencesForwardRules(), forwardRules.state.value.rules)
            assertEquals(
                "Семья",
                chatFolders.state.value
                    .folderOf(7L)
                    ?.name,
            )
        }

    @Test
    fun `import without preferences leaves settings untouched and reports no restore`() =
        runTest {
            val useCase = ImportBackupUseCase(repository, applyUseCase())
            val json = buildBackupJson(emptyList(), 1_000L, preferences = null)

            val result = useCase(json)

            assertFalse(result.preferencesRestored)
            assertEquals(ThemeMode.SYSTEM, settings.state.value.themeMode)
            assertEquals(emptySet<String>(), block.keywords.value)
            assertTrue(
                forwardRules.state.value.rules
                    .isEmpty(),
            )
        }

    private fun preferencesForwardRules(): List<ForwardRule> = expectedPreferences().forwardRules

    @Test
    fun `folder merge keeps existing folders and adds missing ones by name`() =
        runTest {
            chatFolders.setFolders(ChatFolders(folders = listOf(ChatFolder("old", "Семья"))))
            val incoming =
                BackupPreferences(
                    chatFolders = listOf(ChatFolder("a", "Семья"), ChatFolder("b", "Работа")),
                )

            applyUseCase()(incoming)

            val names =
                chatFolders.state.value.folders
                    .map { it.name }
            assertEquals(listOf("Семья", "Работа"), names)
        }
}
