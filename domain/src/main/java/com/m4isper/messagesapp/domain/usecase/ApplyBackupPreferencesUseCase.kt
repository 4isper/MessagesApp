package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.BackupChatStyle
import com.m4isper.messagesapp.domain.backup.BackupPreferences
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ForwardRules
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
import java.util.UUID

/** Применяет настройки, шаблоны, правила, папки и оформление чатов из импортированного JSON-бэкапа. */
class ApplyBackupPreferencesUseCase(
    private val settingsStore: SettingsStore,
    private val templatesStore: TemplatesStore,
    private val spamStore: SpamStore,
    private val archiveRulesStore: ArchiveRulesStore,
    private val blockStore: BlockStore,
    private val forwardRulesStore: ForwardRulesStore,
    private val chatFolderStore: ChatFolderStore,
    private val flagsStore: ConversationFlagsStore,
    private val customizationStore: ConversationCustomizationStore,
    private val conversationsRepository: ConversationRepository,
) {
    suspend operator fun invoke(preferences: BackupPreferences) {
        applyAppearance(settingsStore, preferences)
        applyBehavior(settingsStore, preferences)
        applyLocalRules(preferences)
        applyChatStyles(preferences)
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
        store.setQuietHoursWeekendEnabled(preferences.quietHoursWeekendEnabled)
        store.setQuietHoursWeekendStart(preferences.quietHoursWeekendStartMinutes)
        store.setQuietHoursWeekendEnd(preferences.quietHoursWeekendEndMinutes)
        store.setQuietHoursSkipImportant(preferences.quietHoursSkipImportant)
        store.setMmsQuality(preferences.mmsQuality)
        store.setAutoCompressOldMmsPhotos(preferences.autoCompressOldMmsPhotos)
        store.setAutoReplyEnabled(preferences.autoReplyEnabled)
        store.setAutoReplyText(preferences.autoReplyText)
        store.setAutoReplyStart(preferences.autoReplyStartMinutes)
        store.setAutoReplyEnd(preferences.autoReplyEndMinutes)
        store.setAutoReplyContactsOnly(preferences.autoReplyContactsOnly)
        store.setAutoRetryFailed(preferences.autoRetryFailed)
    }

    private suspend fun applyLocalRules(preferences: BackupPreferences) {
        preferences.templates.forEach { template -> templatesStore.addTemplate(template) }
        spamStore.setSpamRules(preferences.spamRules)
        archiveRulesStore.setRules(preferences.archiveRules)
        blockStore.setBlockedKeywords(preferences.blockedKeywords)
        forwardRulesStore.setRules(ForwardRules(preferences.forwardRules))
        mergeFolders(preferences.chatFolders)
    }

    /** Добавляет недостающие папки по имени, не трогая существующие и их порядок. */
    private suspend fun mergeFolders(incoming: List<ChatFolder>) {
        if (incoming.isEmpty()) return
        val current = chatFolderStore.observeFolders().first()
        val existingNames = current.folders.map { folder -> folder.name.lowercase() }.toSet()
        val additions =
            incoming
                .filter { folder -> folder.name.isNotBlank() && folder.name.trim().lowercase() !in existingNames }
                .distinctBy { folder -> folder.name.trim().lowercase() }
                .map { folder ->
                    ChatFolder(
                        id = UUID.randomUUID().toString(),
                        name = folder.name.trim().take(ChatFolders.MAX_NAME_LENGTH),
                    )
                }
        val merged = (current.folders + additions).take(ChatFolders.MAX_FOLDERS)
        if (merged.size != current.folders.size) chatFolderStore.setFolders(current.copy(folders = merged))
    }

    private suspend fun applyChatStyles(preferences: BackupPreferences) {
        val styles = preferences.chatStyles.filter { style -> style.address.isNotBlank() && style.hasData }
        if (styles.isEmpty()) return
        val existing = conversationsRepository.observeConversations().first()
        var folders = chatFolderStore.observeFolders().first()
        var foldersChanged = false
        for (style in styles) {
            val threadId = findThreadId(existing, style.address) ?: continue
            applyStyle(style, threadId)
            val withFolder = assignFolder(folders, threadId, style.folder.trim())
            folders = withFolder.first
            foldersChanged = foldersChanged || withFolder.second
        }
        if (foldersChanged) chatFolderStore.setFolders(folders)
    }

    private fun findThreadId(
        conversations: List<ConversationSummary>,
        address: String,
    ): Long? =
        conversations
            .firstOrNull { conversation ->
                conversation.participants.any { participant -> sameAddress(participant.address, address) }
            }?.threadId

    private suspend fun applyStyle(
        style: BackupChatStyle,
        threadId: Long,
    ) {
        customizationStore.setCustomization(
            threadId,
            ConversationCustomization(
                title = ConversationCustomization.normalizeTitle(style.title),
                note = ConversationCustomization.normalizeNote(style.note),
                colorIndex = ConversationCustomization.normalizeColor(style.colorIndex),
            ),
        )
        flagsStore.setPinned(threadId, style.pinned)
        flagsStore.setMuted(threadId, style.muted)
        flagsStore.setSoundUri(threadId, style.soundUri.takeIf { it.isNotBlank() })
        flagsStore.setVibration(threadId, !style.vibrationOff)
        flagsStore.setAutoReply(threadId, enabled = !style.autoReplyOff)
        flagsStore.setAutoReplyText(threadId, style.autoReplyText.takeIf { it.isNotBlank() })
        flagsStore.setHidePreview(threadId, style.hidePreview)
    }

    /** Возвращает обновлённые папки и признак изменения; создаёт папку по имени при необходимости. */
    private fun assignFolder(
        folders: ChatFolders,
        threadId: Long,
        folderName: String,
    ): Pair<ChatFolders, Boolean> {
        val existing = folders.folders.firstOrNull { folder -> folder.name.equals(folderName, ignoreCase = true) }
        val folder =
            existing
                ?: folderName
                    .takeIf { it.isNotEmpty() && folders.folders.size < ChatFolders.MAX_FOLDERS }
                    ?.let { name ->
                        ChatFolder(
                            id = UUID.randomUUID().toString(),
                            name = name.take(ChatFolders.MAX_NAME_LENGTH),
                        )
                    }
        return if (folder == null) {
            folders to false
        } else {
            val next =
                folders.copy(
                    folders = if (existing == null) folders.folders + folder else folders.folders,
                    assignments = folders.assignments + (threadId to folder.id),
                )
            next to true
        }
    }
}
