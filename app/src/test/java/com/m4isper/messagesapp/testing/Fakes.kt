package com.m4isper.messagesapp.testing

import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.conversations.threadIdOfKey
import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.model.AutoBackupSnapshot
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ContactCard
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.PhoneContact
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.repository.ArchiveStore
import com.m4isper.messagesapp.domain.repository.AutoBackupHistoryStore
import com.m4isper.messagesapp.domain.repository.AutoBackupStorage
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import com.m4isper.messagesapp.domain.repository.ContactCardRepository
import com.m4isper.messagesapp.domain.repository.ContactsRepository
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.DraftStore
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.MessageRepository
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.MmsAttachmentLoader
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.repository.PinnedMessageStore
import com.m4isper.messagesapp.domain.repository.SavedSearchStore
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import com.m4isper.messagesapp.domain.repository.SecurityStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SimChoiceStore
import com.m4isper.messagesapp.domain.repository.SimRepository
import com.m4isper.messagesapp.domain.repository.SpamStore
import com.m4isper.messagesapp.domain.repository.StarredStore
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

data class SentCall(
    val threadId: Long?,
    val address: String,
    val body: String,
    val subscriptionId: Int?,
)

class FakeMessageSender : MessageSender {
    val sent = mutableListOf<SentCall>()
    val resent = mutableListOf<Message>()
    var nextThreadId: Long = 100L
    var sendResult: (address: String, body: String) -> SendMessageResult = { _, _ ->
        SendMessageResult.Queued(nextThreadId)
    }
    var resendResult: (Message) -> SendMessageResult = { message -> SendMessageResult.Queued(message.threadId) }

    override suspend fun send(
        threadId: Long?,
        address: String,
        body: String,
        subscriptionId: Int?,
    ): SendMessageResult {
        sent += SentCall(threadId, address, body, subscriptionId)
        return sendResult(address, body)
    }

    override suspend fun resend(
        message: Message,
        subscriptionId: Int?,
    ): SendMessageResult {
        resent += message
        return resendResult(message)
    }
}

data class SentMmsCall(
    val threadId: Long?,
    val addresses: List<String>,
    val body: String,
    val subject: String,
    val attachments: List<MmsAttachmentDraft>,
    val subscriptionId: Int?,
)

class FakeMmsSender : MmsSender {
    val sent = mutableListOf<SentMmsCall>()
    val resent = mutableListOf<Message>()
    val dispatched = mutableListOf<MmsSendRequest>()
    val completed = mutableListOf<MmsSendRequest>()
    var nextThreadId: Long = 100L
    var sendResult: (List<String>, String, String, List<MmsAttachmentDraft>) -> SendMessageResult = { _, _, _, _ ->
        SendMessageResult.Queued(nextThreadId)
    }
    var resendResult: (Message) -> SendMessageResult = { message -> SendMessageResult.Queued(message.threadId) }
    var dispatchResult: Boolean = true
    var completeOutcome: MmsSendOutcome = MmsSendOutcome.SENT

    override suspend fun send(
        threadId: Long?,
        addresses: List<String>,
        body: String,
        subject: String,
        attachments: List<MmsAttachmentDraft>,
        subscriptionId: Int?,
    ): SendMessageResult {
        sent += SentMmsCall(threadId, addresses, body, subject, attachments, subscriptionId)
        return sendResult(addresses, body, subject, attachments)
    }

    override suspend fun resend(
        message: Message,
        subscriptionId: Int?,
    ): SendMessageResult {
        resent += message
        return resendResult(message)
    }

    override suspend fun dispatch(request: MmsSendRequest): Boolean {
        dispatched += request
        return dispatchResult
    }

    override suspend fun completeSend(
        request: MmsSendRequest,
        resultCode: Int,
        systemRowUri: String?,
    ): MmsSendOutcome {
        completed += request
        return completeOutcome
    }
}

class FakeMmsAttachmentLoader : MmsAttachmentLoader {
    val results = mutableMapOf<String, MmsAttachmentLoad>()
    var defaultResult: MmsAttachmentLoad = MmsAttachmentLoad.Failed
    val loadedUris = mutableListOf<String>()

    val loadedQualities = mutableListOf<MmsQuality>()
    var nextQuality: MmsQuality = MmsQuality.STANDARD

    override suspend fun load(
        uri: String,
        quality: MmsQuality,
    ): MmsAttachmentLoad {
        loadedUris += uri
        loadedQualities += quality
        return results[uri] ?: defaultResult
    }
}

class FakeMessageRepository : MessageRepository {
    private val flows = mutableMapOf<Long, MutableStateFlow<List<Message>>>()
    var deleteResult: Boolean = true

    fun setMessages(
        threadId: Long,
        messages: List<Message>,
    ) {
        stateOf(threadId).value = messages
    }

    private fun stateOf(threadId: Long): MutableStateFlow<List<Message>> =
        flows.getOrPut(threadId) { MutableStateFlow(emptyList()) }

    override fun observeMessages(threadId: Long): Flow<List<Message>> = stateOf(threadId)

    override suspend fun deleteMessage(message: Message): Boolean {
        if (deleteResult) {
            val state = stateOf(message.threadId)
            state.value = state.value.filterNot { it.stableKey == message.stableKey }
        }
        return deleteResult
    }
}

class FakeConversationRepository : ConversationRepository {
    val conversations = MutableStateFlow<List<ConversationSummary>>(emptyList())
    val readCalls = mutableListOf<Long>()
    val unreadCalls = mutableListOf<Long>()
    var searchResult: List<SearchMessageHit> = emptyList()
    var backupMessages: List<BackupMessage> = emptyList()

    override fun observeConversations(): Flow<List<ConversationSummary>> = conversations

    override suspend fun markRead(threadId: Long) {
        readCalls += threadId
    }

    override suspend fun markUnread(threadId: Long) {
        unreadCalls += threadId
    }

    override suspend fun searchMessages(
        query: String,
        limit: Int,
    ): List<SearchMessageHit> = searchResult

    var messagesByKeys: Map<String, SearchMessageHit> = emptyMap()
    var loadError: Exception? = null

    override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> {
        loadError?.let { throw it }
        return keys.mapNotNull(messagesByKeys::get).sortedByDescending { it.timestampMillis }
    }

    override suspend fun loadMessagesForBackup(): List<BackupMessage> = backupMessages

    var requestedBackupThreads: Set<Long>? = null
    var backupThreadFilterApplied = false

    override suspend fun loadMessagesForBackup(threadIds: Set<Long>?): List<BackupMessage> {
        requestedBackupThreads = threadIds
        backupThreadFilterApplied = threadIds != null
        return backupMessages
    }

    val importedMessages = mutableListOf<BackupMessage>()
    val deletedThreads = mutableListOf<Long>()
    var importResult: ImportWriteResult? = null

    override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult {
        importedMessages += messages
        return importResult ?: ImportWriteResult(imported = messages.size, duplicates = 0, failed = 0)
    }

    var deleteResult: Boolean = true

    override suspend fun deleteConversation(threadId: Long): Boolean {
        deletedThreads += threadId
        return deleteResult
    }

    var existingThreadIds: Set<Long> = emptySet()
    var existingThreadIdsError: Exception? = null

    override suspend fun existingThreadIds(): Set<Long> {
        existingThreadIdsError?.let { throw it }
        return existingThreadIds
    }
}

class FakeStarredStore : StarredStore {
    val keys = MutableStateFlow<Set<String>>(emptySet())

    override fun observeStarredKeys(): Flow<Set<String>> = keys

    override suspend fun setStarred(
        key: String,
        starred: Boolean,
    ) {
        keys.value = if (starred) keys.value + key else keys.value - key
    }
}

class FakeArchiveStore : ArchiveStore {
    val archived = MutableStateFlow<Set<Long>>(emptySet())

    override fun observeArchivedThreadIds(): Flow<Set<Long>> = archived

    override suspend fun setArchived(
        threadId: Long,
        archived: Boolean,
    ) {
        this.archived.value =
            if (archived) this.archived.value + threadId else this.archived.value - threadId
    }
}

class FakeBlockStore : BlockStore {
    val addresses = MutableStateFlow<Set<String>>(emptySet())
    val keywords = MutableStateFlow<Set<String>>(emptySet())

    override fun observeBlockedAddresses(): Flow<Set<String>> = addresses

    override suspend fun block(address: String) {
        addresses.value += address
    }

    override suspend fun unblock(address: String) {
        addresses.value -= address
    }

    override suspend fun isBlocked(address: String): Boolean = address in addresses.value

    override fun observeBlockedKeywords(): Flow<Set<String>> = keywords

    override suspend fun setBlockedKeywords(keywords: Set<String>) {
        this.keywords.value = keywords
    }

    override suspend fun isKeywordBlocked(body: String): Boolean =
        keywords.value.any { keyword -> body.contains(keyword, ignoreCase = true) }
}

class FakeChatFolderStore : ChatFolderStore {
    val state = MutableStateFlow(ChatFolders())

    override fun observeFolders(): Flow<ChatFolders> = state

    override suspend fun setFolders(folders: ChatFolders) {
        state.value = folders
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        val current = state.value
        val valid = current.folders.map { folder -> folder.id }.toSet()
        state.value =
            current.copy(
                assignments =
                    current.assignments.filter { (threadId, folderId) ->
                        threadId in existingThreadIds && folderId in valid
                    },
            )
    }
}

class FakeArchiveRulesStore : ArchiveRulesStore {
    val state = MutableStateFlow(ArchiveRules())

    override fun observeRules(): Flow<ArchiveRules> = state

    override suspend fun setRules(rules: ArchiveRules) {
        state.value = rules
    }
}

class FakeForwardRulesStore : ForwardRulesStore {
    val state = MutableStateFlow(ForwardRules())

    override fun observeRules(): Flow<ForwardRules> = state

    override suspend fun setRules(rules: ForwardRules) {
        state.value = rules
    }
}

class FakeSpamStore : SpamStore {
    val rules = MutableStateFlow(SpamRules())
    val addresses = MutableStateFlow<Set<String>>(emptySet())

    override fun observeSpamRules(): Flow<SpamRules> = rules

    override fun observeSpamAddresses(): Flow<Set<String>> = addresses

    override suspend fun setSpamRules(rules: SpamRules) {
        this.rules.value = rules
    }

    override suspend fun setSpam(
        address: String,
        spam: Boolean,
    ) {
        val next =
            if (spam) {
                addresses.value + address
            } else {
                addresses.value
                    .filterNot {
                        sameAddress(
                            it,
                            address,
                        )
                    }.toSet()
            }
        addresses.value = next
    }

    override suspend fun isSpam(address: String): Boolean = addresses.value.any { sameAddress(it, address) }
}

class FakeFlagsStore : ConversationFlagsStore {
    val state = MutableStateFlow(ConversationFlags())

    override fun observeFlags(): Flow<ConversationFlags> = state

    override suspend fun setPinned(
        threadId: Long,
        pinned: Boolean,
    ) {
        state.value =
            state.value.copy(
                pinnedThreadIds =
                    if (pinned) state.value.pinnedThreadIds + threadId else state.value.pinnedThreadIds - threadId,
            )
    }

    override suspend fun setMuted(
        threadId: Long,
        muted: Boolean,
    ) {
        state.value =
            state.value.copy(
                mutedThreadIds =
                    if (muted) state.value.mutedThreadIds + threadId else state.value.mutedThreadIds - threadId,
                mutedUntilMillis = state.value.mutedUntilMillis - threadId,
            )
    }

    override suspend fun muteUntil(
        threadId: Long,
        untilMillis: Long,
    ) {
        state.value =
            state.value.copy(
                mutedThreadIds = state.value.mutedThreadIds - threadId,
                mutedUntilMillis = state.value.mutedUntilMillis + (threadId to untilMillis),
            )
    }

    override suspend fun setSoundUri(
        threadId: Long,
        uri: String?,
    ) {
        state.value =
            state.value.copy(
                soundUris =
                    if (uri.isNullOrBlank()) {
                        state.value.soundUris - threadId
                    } else {
                        state.value.soundUris + (threadId to uri)
                    },
            )
    }

    override suspend fun setVibration(
        threadId: Long,
        enabled: Boolean,
    ) {
        state.value =
            state.value.copy(
                vibrationOffThreadIds =
                    if (enabled) {
                        state.value.vibrationOffThreadIds - threadId
                    } else {
                        state.value.vibrationOffThreadIds + threadId
                    },
            )
    }

    override suspend fun setLocked(
        threadId: Long,
        locked: Boolean,
    ) {
        state.value =
            state.value.copy(
                lockedThreadIds =
                    if (locked) state.value.lockedThreadIds + threadId else state.value.lockedThreadIds - threadId,
            )
    }

    override suspend fun clearLocked() {
        state.value = state.value.copy(lockedThreadIds = emptySet())
    }

    override suspend fun snoozeUntil(
        threadId: Long,
        untilMillis: Long,
    ) {
        state.value = state.value.copy(snoozedUntilMillis = state.value.snoozedUntilMillis + (threadId to untilMillis))
    }

    override suspend fun clearSnooze(threadId: Long) {
        state.value = state.value.copy(snoozedUntilMillis = state.value.snoozedUntilMillis - threadId)
    }

    override suspend fun setAutoReply(
        threadId: Long,
        enabled: Boolean,
    ) {
        state.value =
            state.value.copy(
                autoReplyOffThreadIds =
                    if (enabled) {
                        state.value.autoReplyOffThreadIds - threadId
                    } else {
                        state.value.autoReplyOffThreadIds + threadId
                    },
            )
    }

    override suspend fun setHidePreview(
        threadId: Long,
        hidden: Boolean,
    ) {
        state.value =
            state.value.copy(
                hidePreviewThreadIds =
                    if (hidden) {
                        state.value.hidePreviewThreadIds + threadId
                    } else {
                        state.value.hidePreviewThreadIds - threadId
                    },
            )
    }

    override suspend fun setAutoReplyText(
        threadId: Long,
        text: String?,
    ) {
        val normalized = text?.trim()?.takeIf { it.isNotEmpty() }
        val texts = state.value.autoReplyTexts
        state.value =
            state.value.copy(
                autoReplyTexts =
                    if (normalized == null) {
                        texts - threadId
                    } else {
                        texts + (threadId to normalized)
                    },
            )
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        val current = state.value
        state.value =
            current.copy(
                pinnedThreadIds = current.pinnedThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                mutedThreadIds = current.mutedThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                mutedUntilMillis = current.mutedUntilMillis.filterKeys { it in existingThreadIds },
                soundUris = current.soundUris.filterKeys { it in existingThreadIds },
                vibrationOffThreadIds =
                    current.vibrationOffThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                lockedThreadIds = current.lockedThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                snoozedUntilMillis = current.snoozedUntilMillis.filterKeys { it in existingThreadIds },
                autoReplyOffThreadIds =
                    current.autoReplyOffThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                hidePreviewThreadIds =
                    current.hidePreviewThreadIds.filterTo(mutableSetOf()) { it in existingThreadIds },
                autoReplyTexts = current.autoReplyTexts.filterKeys { it in existingThreadIds },
            )
    }
}

/** Оформление чатов в памяти: используется тестами очистки и корзины. */
class FakeCustomizationStore : ConversationCustomizationStore {
    val state = MutableStateFlow<Map<Long, ConversationCustomization>>(emptyMap())

    override fun observeCustomizations(): Flow<Map<Long, ConversationCustomization>> = state

    override suspend fun setCustomization(
        threadId: Long,
        customization: ConversationCustomization,
    ) {
        state.value =
            if (customization.isEmpty) {
                state.value - threadId
            } else {
                state.value + (threadId to customization)
            }
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        state.value = state.value.filterKeys { it in existingThreadIds }
    }
}

class FakeDraftStore : DraftStore {
    val drafts = MutableStateFlow<Map<String, String>>(emptyMap())

    override suspend fun load(key: String): String = drafts.value[key].orEmpty()

    override suspend fun save(
        key: String,
        text: String,
    ) {
        drafts.value = drafts.value + (key to text)
    }

    override suspend fun clear(key: String) {
        drafts.value = drafts.value - key
    }

    override fun observeDrafts(): Flow<Map<String, String>> = drafts

    override suspend fun prune(existingThreadIds: Set<Long>) {
        drafts.value =
            drafts.value.filterKeys { key ->
                val threadId = threadIdOfKey(key)
                threadId == null || threadId in existingThreadIds
            }
    }
}

class FakeTemplatesStore : TemplatesStore {
    val state = MutableStateFlow<List<MessageTemplate>>(emptyList())

    override fun observeTemplates(): Flow<List<MessageTemplate>> = state

    override suspend fun addTemplate(template: MessageTemplate) {
        if (state.value.none { it.text == template.text && it.category == template.category }) {
            state.value = state.value + template
        }
    }

    override suspend fun removeTemplate(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }
}

class FakeScheduledStore : ScheduledMessageStore {
    val state = MutableStateFlow<List<ScheduledMessage>>(emptyList())

    override fun observeScheduledMessages(): Flow<List<ScheduledMessage>> = state

    override suspend fun add(message: ScheduledMessage) {
        state.value = (state.value.filterNot { it.id == message.id } + message).sortedBy { it.sendAtMillis }
    }

    override suspend fun remove(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }
}

class FakeSimRepository : SimRepository {
    var sims: List<SimInfo> = emptyList()
    var systemDefaultSimId: Int? = null

    override suspend fun activeSims(): List<SimInfo> = sims

    override suspend fun defaultSmsSimId(): Int? = systemDefaultSimId
}

class FakeSimChoiceStore : SimChoiceStore {
    val choices = mutableMapOf<String, Int?>()

    override suspend fun chosenSim(key: String): Int? = choices[key]

    override suspend fun setChosenSim(
        key: String,
        subscriptionId: Int?,
    ) {
        choices[key] = subscriptionId
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        choices.keys
            .filter { key ->
                val threadId = threadIdOfKey(key)
                threadId != null && threadId !in existingThreadIds
            }.forEach(choices::remove)
    }
}

class FakeSettingsStore : SettingsStore {
    val state = MutableStateFlow(AppSettings())

    override fun observeSettings(): Flow<AppSettings> = state

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        state.value = state.value.copy(dynamicColor = enabled)
    }

    override suspend fun setAmoledBlack(enabled: Boolean) {
        state.value = state.value.copy(amoledBlack = enabled)
    }

    override suspend fun setAccentColor(color: AccentColor) {
        state.value = state.value.copy(accentColor = color)
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        state.value = state.value.copy(notificationsEnabled = enabled)
    }

    override suspend fun setDefaultSimId(subscriptionId: Int?) {
        state.value = state.value.copy(defaultSimId = subscriptionId)
    }

    override suspend fun setAppLanguage(language: String) {
        state.value = state.value.copy(appLanguage = language)
    }

    override suspend fun setSwipeStartAction(action: SwipeAction) {
        state.value = state.value.copy(swipeStartAction = action)
    }

    override suspend fun setSwipeEndAction(action: SwipeAction) {
        state.value = state.value.copy(swipeEndAction = action)
    }

    override suspend fun setUnreadReminderMinutes(minutes: Int) {
        state.value = state.value.copy(unreadReminderMinutes = minutes)
    }

    override suspend fun setChatTextSize(size: ChatTextSize) {
        state.value = state.value.copy(chatTextSize = size)
    }

    override suspend fun setRetentionDays(days: Int) {
        state.value = state.value.copy(retentionDays = days)
    }

    override suspend fun setAutoDeleteOtp(enabled: Boolean) {
        state.value = state.value.copy(autoDeleteOtp = enabled)
    }

    override suspend fun setAutoBackupIntervalDays(days: Int) {
        state.value = state.value.copy(autoBackupIntervalDays = days)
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

    override suspend fun setQuietHoursEnabled(enabled: Boolean) {
        state.value = state.value.copy(quietHoursEnabled = enabled)
    }

    override suspend fun setQuietHoursStart(minutes: Int) {
        state.value = state.value.copy(quietHoursStartMinutes = minutes.coerceIn(0, 1439))
    }

    override suspend fun setQuietHoursEnd(minutes: Int) {
        state.value = state.value.copy(quietHoursEndMinutes = minutes.coerceIn(0, 1439))
    }

    override suspend fun setAutoBackupLastFailedAtMillis(millis: Long) {
        state.value = state.value.copy(autoBackupLastFailedAtMillis = millis)
    }

    override suspend fun setAutoBackupLastBytes(bytes: Long) {
        state.value = state.value.copy(autoBackupLastBytes = bytes)
    }

    override suspend fun setMmsQuality(quality: MmsQuality) {
        state.value = state.value.copy(mmsQuality = quality)
    }

    override suspend fun setAutoCompressOldMmsPhotos(enabled: Boolean) {
        state.value = state.value.copy(autoCompressOldMmsPhotos = enabled)
    }

    override suspend fun setAutoReplyEnabled(enabled: Boolean) {
        state.value = state.value.copy(autoReplyEnabled = enabled)
    }

    override suspend fun setAutoRetryFailed(enabled: Boolean) {
        state.value = state.value.copy(autoRetryFailed = enabled)
    }

    override suspend fun setAutoReplyText(text: String) {
        state.value = state.value.copy(autoReplyText = text)
    }

    override suspend fun setAutoReplyStart(minutes: Int) {
        state.value = state.value.copy(autoReplyStartMinutes = minutes)
    }

    override suspend fun setAutoReplyEnd(minutes: Int) {
        state.value = state.value.copy(autoReplyEndMinutes = minutes)
    }

    override suspend fun setQuietHoursWeekendEnabled(enabled: Boolean) {
        state.value = state.value.copy(quietHoursWeekendEnabled = enabled)
    }

    override suspend fun setQuietHoursWeekendStart(minutes: Int) {
        state.value = state.value.copy(quietHoursWeekendStartMinutes = minutes.coerceIn(0, 1439))
    }

    override suspend fun setQuietHoursWeekendEnd(minutes: Int) {
        state.value = state.value.copy(quietHoursWeekendEndMinutes = minutes.coerceIn(0, 1439))
    }

    override suspend fun setQuietHoursSkipImportant(enabled: Boolean) {
        state.value = state.value.copy(quietHoursSkipImportant = enabled)
    }

    override suspend fun setAutoReplyContactsOnly(enabled: Boolean) {
        state.value = state.value.copy(autoReplyContactsOnly = enabled)
    }

    override suspend fun setSignatureEnabled(enabled: Boolean) {
        state.value = state.value.copy(signatureEnabled = enabled)
    }

    override suspend fun setSignatureText(text: String) {
        state.value = state.value.copy(signatureText = text.trim())
    }

    override suspend fun setSimSoundUri(
        subscriptionId: Int,
        uri: String?,
    ) {
        val current = state.value.simSoundUris
        state.value =
            state.value.copy(
                simSoundUris =
                    if (uri == null) current - subscriptionId else current + (subscriptionId to uri.trim()),
            )
    }

    override suspend fun setSimVibration(
        subscriptionId: Int,
        enabled: Boolean,
    ) {
        val current = state.value.simVibrationOff
        state.value =
            state.value.copy(
                simVibrationOff = if (enabled) current - subscriptionId else current + subscriptionId,
            )
    }
}

/** Хранилище автокопий в памяти: запоминает вызовы записи и умеет имитировать отказ. */
class FakeAutoBackupStorage : AutoBackupStorage {
    val saves = mutableListOf<Triple<String, String, String>>()
    var result = true
    var latest: AutoBackupSnapshot? = null
    var latestFolder: String? = null
    val named = mutableMapOf<String, AutoBackupSnapshot>()

    override suspend fun save(
        folderUri: String,
        fileName: String,
        content: String,
    ): Boolean {
        if (result) saves += Triple(folderUri, fileName, content)
        return result
    }

    override suspend fun readLatest(folderUri: String): AutoBackupSnapshot? {
        latestFolder = folderUri
        return latest
    }

    override suspend fun read(
        folderUri: String,
        fileName: String,
    ): AutoBackupSnapshot? {
        latestFolder = folderUri
        return named[fileName]
    }
}

/** История автобэкапов в памяти для тестов. */
class FakeAutoBackupHistoryStore : AutoBackupHistoryStore {
    val state = MutableStateFlow<List<AutoBackupRecord>>(emptyList())

    override fun observeHistory(): Flow<List<AutoBackupRecord>> = state

    override suspend fun record(record: AutoBackupRecord) {
        state.value = (state.value + record).sortedByDescending { it.atMillis }.take(5)
    }
}

class FakeSecurityStore : SecurityStore {
    val state = MutableStateFlow(AppSecurity())

    override fun observeSecurity(): Flow<AppSecurity> = state

    override suspend fun setAppLock(
        enabled: Boolean,
        pinHash: String,
    ) {
        val biometrics = if (enabled) state.value.appLockBiometrics else false
        state.value =
            state.value.copy(
                appLockEnabled = enabled,
                pinHash = pinHash,
                appLockBiometrics = biometrics,
            )
    }

    override suspend fun setSecureWindow(enabled: Boolean) {
        state.value = state.value.copy(secureWindow = enabled)
    }

    override suspend fun setBiometrics(enabled: Boolean) {
        state.value = state.value.copy(appLockBiometrics = enabled && state.value.appLockEnabled)
    }

    override suspend fun setLockTimeout(seconds: Int) {
        state.value = state.value.copy(lockTimeoutSeconds = seconds)
    }

    override suspend fun setHideNotificationPreviews(enabled: Boolean) {
        state.value = state.value.copy(hideNotificationPreviews = enabled)
    }
}

class FakeSavedSearchStore : SavedSearchStore {
    val state = MutableStateFlow<List<String>>(emptyList())

    override fun observeSavedSearches(): Flow<List<String>> = state

    override suspend fun add(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty() && trimmed !in state.value) state.value = state.value + trimmed
    }

    override suspend fun remove(query: String) {
        state.value = state.value - query
    }
}

class FakeContactsRepository : ContactsRepository {
    var contacts: List<PhoneContact> = emptyList()
    var error: Exception? = null

    override suspend fun loadContacts(): List<PhoneContact> {
        error?.let { throw it }
        return contacts
    }
}

class FakeContactCardRepository : ContactCardRepository {
    val cards = mutableMapOf<String, ContactCard>()

    override suspend fun load(contactUri: String): ContactCard? = cards[contactUri]
}

class FakePinnedStore : PinnedMessageStore {
    val state = MutableStateFlow<List<String>>(emptyList())

    override fun observePinnedKeys(): Flow<List<String>> = state

    override suspend fun setPinned(
        key: String,
        pinned: Boolean,
    ) {
        val current = state.value
        state.value =
            if (pinned) {
                (listOf(key) + (current - key)).take(PinnedMessageStore.MAX_COUNT)
            } else {
                current - key
            }
    }
}
