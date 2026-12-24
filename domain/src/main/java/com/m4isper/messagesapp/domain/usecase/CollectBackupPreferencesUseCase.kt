package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import kotlinx.coroutines.flow.first

/** Собирает текущие настройки, шаблоны и правила для записи в JSON-бэкап. */
class CollectBackupPreferencesUseCase(
    private val settingsStore: SettingsStore,
    private val templatesStore: TemplatesStore,
    private val spamStore: SpamStore,
    private val archiveRulesStore: ArchiveRulesStore,
    private val blockStore: BlockStore,
) {
    suspend operator fun invoke(): BackupPreferences {
        val settings = settingsStore.observeSettings().first()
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
            mmsQuality = settings.mmsQuality,
            autoReplyEnabled = settings.autoReplyEnabled,
            autoReplyText = settings.autoReplyText,
            autoReplyStartMinutes = settings.autoReplyStartMinutes,
            autoReplyEndMinutes = settings.autoReplyEndMinutes,
            autoRetryFailed = settings.autoRetryFailed,
            templates = templatesStore.observeTemplates().first(),
            spamRules = spamStore.observeSpamRules().first(),
            archiveRules = archiveRulesStore.observeRules().first(),
            blockedKeywords = blockStore.observeBlockedKeywords().first(),
        )
    }
}
