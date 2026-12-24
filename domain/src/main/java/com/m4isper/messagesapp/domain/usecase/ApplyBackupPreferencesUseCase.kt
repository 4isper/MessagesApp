package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.repository.TemplatesStore

/** Применяет настройки, шаблоны и правила из импортированного JSON-бэкапа. */
class ApplyBackupPreferencesUseCase(
    private val settingsStore: SettingsStore,
    private val templatesStore: TemplatesStore,
    private val spamStore: SpamStore,
    private val archiveRulesStore: ArchiveRulesStore,
    private val blockStore: BlockStore,
) {
    suspend operator fun invoke(preferences: BackupPreferences) {
        applyAppearance(settingsStore, preferences)
        applyBehavior(settingsStore, preferences)
        applyLocalRules(preferences)
    }

    private suspend fun applyAppearance(
        store: SettingsStore,
        preferences: BackupPreferences,
    ) {
        store.setThemeMode(preferences.themeMode)
        store.setDynamicColor(preferences.dynamicColor)
        store.setAmoledBlack(preferences.amoledBlack)
        store.setAccentColor(preferences.accentColor)
        store.setChatTextSize(preferences.chatTextSize)
        store.setSwipeStartAction(preferences.swipeStartAction)
        store.setSwipeEndAction(preferences.swipeEndAction)
    }

    private suspend fun applyBehavior(
        store: SettingsStore,
        preferences: BackupPreferences,
    ) {
        store.setNotificationsEnabled(preferences.notificationsEnabled)
        store.setUnreadReminderMinutes(preferences.unreadReminderMinutes)
        store.setRetentionDays(preferences.retentionDays)
        store.setAutoDeleteOtp(preferences.autoDeleteOtp)
        store.setQuietHoursEnabled(preferences.quietHoursEnabled)
        store.setQuietHoursStart(preferences.quietHoursStartMinutes)
        store.setQuietHoursEnd(preferences.quietHoursEndMinutes)
        store.setMmsQuality(preferences.mmsQuality)
        store.setAutoReplyEnabled(preferences.autoReplyEnabled)
        store.setAutoReplyText(preferences.autoReplyText)
        store.setAutoReplyStart(preferences.autoReplyStartMinutes)
        store.setAutoReplyEnd(preferences.autoReplyEndMinutes)
        store.setAutoRetryFailed(preferences.autoRetryFailed)
    }

    private suspend fun applyLocalRules(preferences: BackupPreferences) {
        preferences.templates.forEach { template -> templatesStore.addTemplate(template) }
        spamStore.setSpamRules(preferences.spamRules)
        archiveRulesStore.setRules(preferences.archiveRules)
        blockStore.setBlockedKeywords(preferences.blockedKeywords)
    }
}
