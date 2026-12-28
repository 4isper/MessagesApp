package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.BackupChatStyle
import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import kotlinx.coroutines.flow.first

/** Собирает текущие настройки, шаблоны, правила, папки и оформление чатов для JSON-бэкапа. */
class CollectBackupPreferencesUseCase(
    private val settingsStore: SettingsStore,
    private val templatesStore: TemplatesStore,
    private val spamStore: SpamStore,
    private val archiveRulesStore: ArchiveRulesStore,
    private val blockStore: BlockStore,
    private val forwardRulesStore: ForwardRulesStore,
    private val chatFolderStore: ChatFolderStore,
    private val flagsStore: ConversationFlagsStore,
    private val customizationStore: ConversationCustomizationStore,
    private val conversations: ConversationRepository,
) {
    suspend operator fun invoke(): BackupPreferences {
        val settings = settingsStore.observeSettings().first()
        val folders = chatFolderStore.observeFolders().first()
        val chatStyles = collectChatStyles(folders)
        return BackupPreferences(
            themeMode = settings.themeMode,
            dynamicColor = settings.dynamicColor,
            amoledBlack = settings.amoledBlack,
            accentColor = settings.accentColor,
            notificationsEnabled = settings.notificationsEnabled,
            swipeStartAction = settings.swipeStartAction,
            swipeEndAction = settings.swipeEndAction,
            unreadReminderMinutes = settings.unreadReminderMinutes,
            chatTextSize = settings.chatTextSize,
            retentionDays = settings.retentionDays,
            autoDeleteOtp = settings.autoDeleteOtp,
            quietHoursEnabled = settings.quietHoursEnabled,
            quietHoursStartMinutes = settings.quietHoursStartMinutes,
            quietHoursEndMinutes = settings.quietHoursEndMinutes,
            quietHoursWeekendEnabled = settings.quietHoursWeekendEnabled,
            quietHoursWeekendStartMinutes = settings.quietHoursWeekendStartMinutes,
            quietHoursWeekendEndMinutes = settings.quietHoursWeekendEndMinutes,
            quietHoursSkipImportant = settings.quietHoursSkipImportant,
            mmsQuality = settings.mmsQuality,
            autoCompressOldMmsPhotos = settings.autoCompressOldMmsPhotos,
            autoReplyEnabled = settings.autoReplyEnabled,
            autoReplyText = settings.autoReplyText,
            autoReplyStartMinutes = settings.autoReplyStartMinutes,
            autoReplyEndMinutes = settings.autoReplyEndMinutes,
            autoReplyContactsOnly = settings.autoReplyContactsOnly,
            autoRetryFailed = settings.autoRetryFailed,
            templates = templatesStore.observeTemplates().first(),
            spamRules = spamStore.observeSpamRules().first(),
            archiveRules = archiveRulesStore.observeRules().first(),
            blockedKeywords = blockStore.observeBlockedKeywords().first(),
            forwardRules = forwardRulesStore.observeRules().first().rules,
            chatFolders = folders.folders,
            chatStyles = chatStyles,
        )
    }

    private suspend fun collectChatStyles(folders: ChatFolders): List<BackupChatStyle> =
        chatStylesOf(
            conversations.observeConversations().first(),
            flagsStore.observeFlags().first(),
            customizationStore.observeCustomizations().first(),
            folders,
        )
}

private fun chatStylesOf(
    conversations: List<ConversationSummary>,
    flags: ConversationFlags,
    customizations: Map<Long, ConversationCustomization>,
    folders: ChatFolders,
): List<BackupChatStyle> =
    conversations
        .mapNotNull { conversation ->
            val threadId = conversation.threadId
            val custom = customizations[threadId]
            val style =
                BackupChatStyle(
                    address =
                        conversation.primary
                            ?.address
                            ?.trim()
                            .orEmpty(),
                    title = custom?.title.orEmpty(),
                    note = custom?.note.orEmpty(),
                    colorIndex = custom?.colorIndex,
                    pinned = flags.isPinned(threadId),
                    muted = threadId in flags.mutedThreadIds,
                    soundUri = flags.soundUris[threadId].orEmpty(),
                    vibrationOff = flags.isVibrationOff(threadId),
                    autoReplyOff = flags.isAutoReplyOff(threadId),
                    autoReplyText = flags.autoReplyText(threadId).orEmpty(),
                    hidePreview = flags.hidesPreview(threadId),
                    folder = folders.folderOf(threadId)?.name.orEmpty(),
                )
            style.takeIf { it.address.isNotEmpty() && it.hasData }
        }.distinctBy { style -> style.address }
