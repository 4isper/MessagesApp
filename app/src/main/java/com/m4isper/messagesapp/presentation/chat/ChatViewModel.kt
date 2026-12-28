package com.m4isper.messagesapp.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.draftKey
import com.m4isper.messagesapp.domain.conversations.mergeDraftPrefill
import com.m4isper.messagesapp.domain.conversations.quotedReplyBody
import com.m4isper.messagesapp.domain.conversations.simKey
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.sim.resolveDefaultSim
import com.m4isper.messagesapp.domain.sim.resolveEffectiveSim
import com.m4isper.messagesapp.domain.sim.resolveSimChoice
import com.m4isper.messagesapp.domain.usecase.AddScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.BuildContactVCardUseCase
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.ClearDraftUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadDraftUseCase
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSystemDefaultSimUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationUnreadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationFlagsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObservePinnedKeysUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredKeysUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveTemplatesUseCase
import com.m4isper.messagesapp.domain.usecase.RetryMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SaveDraftUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.SendMessageUseCase
import com.m4isper.messagesapp.domain.usecase.SendMmsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationAutoReplyTextUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationAutoReplyUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationHidePreviewUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationLockUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSoundUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationVibrationUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessagePinnedUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessageStarredUseCase
import com.m4isper.messagesapp.domain.usecase.SetSpamAddressUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.scheduled.ScheduledAttachmentFiles
import com.m4isper.messagesapp.presentation.security.ChatLockSession
import com.m4isper.messagesapp.presentation.snooze.ConversationSnoozeController
import com.m4isper.messagesapp.presentation.snooze.SnoozeAlarmScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/** Открытый диалог: существующая ветка или новый номер без ветки. */
private data class SendOutcome(
    val firstQueued: SendMessageResult.Queued? = null,
    val rejection: SendFailureReason? = null,
)

private data class ChatTarget(
    val threadId: Long? = null,
    val address: String? = null,
    val title: String = "",
    val contactId: Long? = null,
    val extraAddresses: List<String> = emptyList(),
)

/**
 * Запоминает первое непрочитанное входящее при открытии чата, пока провайдер
 * ещё не снял флаг прочтения, и только затем отмечает ветку прочитанной.
 */
private class ChatUnreadTracker {
    val firstUnreadKey = MutableStateFlow<String?>(null)
    private var pendingThreadId: Long? = null
    private var readRequested = false

    fun onOpen(threadId: Long?) {
        firstUnreadKey.value = null
        pendingThreadId = threadId
        readRequested = threadId != null
    }

    fun onMessages(
        threadId: Long?,
        messages: List<Message>,
        markRead: (Long) -> Unit,
    ) {
        if (threadId == null || pendingThreadId != threadId) return
        firstUnreadKey.value = messages.firstOrNull { !it.isOutgoing && !it.isRead }?.stableKey
        pendingThreadId = null
        if (readRequested) {
            readRequested = false
            markRead(threadId)
        }
    }

    fun requestMarkRead(
        threadId: Long,
        markRead: (Long) -> Unit,
    ) {
        if (pendingThreadId == threadId) {
            readRequested = true
        } else {
            markRead(threadId)
        }
    }
}

/** Сообщение, на которое отвечает пользователь: цель ответа и сборка текста с цитатой. */
private class ChatReplyState {
    val target = MutableStateFlow<Message?>(null)

    fun start(message: Message) {
        target.value = message
    }

    fun cancel() {
        target.value = null
    }

    /** Текст к отправке: цитата исходного сообщения перед черновиком, если ответ выбран. */
    fun bodyFor(draft: String): String = target.value?.let { quotedReplyBody(it.body, draft) } ?: draft
}

/** Постановка текущего черновика в отложенные: проверки, очистка поля и запись в хранилище. */
private class ChatDraftScheduler(
    private val composerDraft: ChatComposerDraft,
    private val scheduledDrafts: ChatScheduledDraft,
    private val resolveSim: () -> Int?,
    private val currentTarget: () -> ChatTarget?,
) {
    fun scheduleAfter(delayMillis: Long) = scheduleAt(System.currentTimeMillis() + delayMillis)

    fun scheduleAt(
        sendAtMillis: Long,
        repeat: RepeatRule = RepeatRule.NONE,
        repeatDays: Set<DayOfWeek> = emptySet(),
    ) {
        val current = currentTarget()
        val address = current?.address
        val text = composerDraft.draft.value.trim()
        val attachments = composerDraft.attachments.value
        val subject = composerDraft.subject.value.trim()
        val hasContent = text.isNotEmpty() || attachments.isNotEmpty() || subject.isNotEmpty()
        if (current == null || address == null || !hasContent) return
        if (sendAtMillis <= System.currentTimeMillis()) return
        val scheduled =
            scheduledDrafts.schedule(
                threadId = current.threadId,
                address = address,
                text = text,
                sendAtMillis = sendAtMillis,
                subscriptionId = resolveSim(),
                draftKey = draftKey(current.threadId, address),
                repeat = repeat,
                repeatDays = repeatDays,
                subject = subject,
                attachments = attachments,
            )
        if (scheduled) composerDraft.clearAll()
    }

    fun cancel(id: String) = scheduledDrafts.cancel(id)

    fun restore(message: ScheduledMessage) = scheduledDrafts.restore(message)
}

/** Пометка адреса открытого чата как спама. */
private class ChatSpamReporter(
    private val scope: CoroutineScope,
    private val setSpamAddress: SetSpamAddressUseCase,
    private val address: () -> String?,
) {
    fun mark() {
        val target = address().orEmpty()
        if (target.isBlank()) return
        scope.launch { setSpamAddress(target, true) }
    }
}

/** Прочитанность при открытии чата и подстановка prefill-текста в черновик. */
private class ChatReadTracker(
    private val scope: CoroutineScope,
    private val composerDraft: ChatComposerDraft,
    private val saveDraft: SaveDraftUseCase,
    private val markConversationRead: MarkConversationReadUseCase,
    private val notificationStyle: ChatNotificationStyle,
    private val lockController: ChatLockController,
) {
    fun applyPrefill(
        next: ChatTarget,
        prefill: String?,
    ) {
        if (prefill.isNullOrBlank()) return
        val key = draftKey(next.threadId, next.address)
        val merged = mergeDraftPrefill(composerDraft.draft.value, prefill)
        composerDraft.setDraft(merged)
        scope.launch { saveDraft(key, merged) }
    }

    fun markRead(threadId: Long) {
        scope.launch { markConversationRead(threadId) }
    }

    /** Открытие закрытого чата не отмечает переписку прочитанной, пока не введён PIN. */
    fun markReadOnOpen(threadId: Long) {
        val locked = notificationStyle.flags.value?.isLocked(threadId) == true
        if (!locked || lockController.isUnlocked(threadId)) markRead(threadId)
    }
}

/** Беззвучный режим открытого чата: навсегда или на время. */
private class ChatMuteController(
    private val scope: CoroutineScope,
    private val setMutedUseCase: SetConversationMutedUseCase,
    private val setMutedUntilUseCase: SetConversationMutedUntilUseCase,
    private val threadId: () -> Long?,
) {
    fun setMuted(muted: Boolean) {
        val id = threadId() ?: return
        scope.launch { setMutedUseCase(id, muted) }
    }

    fun muteFor(durationMillis: Long) {
        val id = threadId() ?: return
        if (durationMillis <= 0L) return
        scope.launch { setMutedUntilUseCase(id, System.currentTimeMillis() + durationMillis) }
    }
}

/** Настройки звука и вибрации уведомлений по диалогам. */
private class ChatNotificationStyle(
    private val scope: CoroutineScope,
    observeFlags: ObserveConversationFlagsUseCase,
    private val setSoundUseCase: SetConversationSoundUseCase,
    private val setVibrationUseCase: SetConversationVibrationUseCase,
) {
    /** `null` — флаги ещё не прочитаны: экран чата не должен мигнуть закрытой перепиской. */
    val flags = MutableStateFlow<ConversationFlags?>(null)

    init {
        scope.launch {
            observeFlags()
                .catch { emit(ConversationFlags()) }
                .collect { value -> flags.value = value }
        }
    }

    fun setSoundUri(
        threadId: Long,
        uri: String?,
    ) {
        scope.launch { setSoundUseCase(threadId, uri) }
    }

    fun setVibration(
        threadId: Long,
        enabled: Boolean,
    ) {
        scope.launch { setVibrationUseCase(threadId, enabled) }
    }
}

/** Снимок для замка открытого диалога: флаги, защита приложения и открытые в сеансе чаты. */
private data class ChatLockSnapshot(
    val flags: ConversationFlags,
    val security: AppSecurity,
    val unlockedIds: Set<Long>,
    val lockedListUnlocked: Boolean,
)

/** Собирает флаги, защиту и сеанс замка в один поток; до первой сборки — `null`. */
private class ChatLockObserver(
    scope: CoroutineScope,
    observeFlags: ObserveConversationFlagsUseCase,
    observeSecurity: ObserveSecurityUseCase,
    session: ChatLockSession,
) {
    val snapshot: StateFlow<ChatLockSnapshot?> =
        combine(
            observeFlags().catch { emit(ConversationFlags()) },
            observeSecurity().catch { emit(AppSecurity()) },
            session.unlockedThreadIds,
            session.lockedListUnlocked,
        ) { flags, security, unlockedIds, lockedListUnlocked ->
            ChatLockSnapshot(flags, security, unlockedIds, lockedListUnlocked)
        }.stateIn(scope = scope, started = SharingStarted.Eagerly, initialValue = null)
}

/** Замок открытого диалога: поставить или снять замок, включить защиту и открыть чат по PIN. */
private class ChatLockController(
    private val scope: CoroutineScope,
    private val session: ChatLockSession,
    private val setConversationLock: SetConversationLockUseCase,
    private val setAppLock: SetAppLockUseCase,
) {
    /** Замок на текущий сеанс остаётся открытым: пользователь уже внутри чата. */
    fun setLocked(
        threadId: Long,
        locked: Boolean,
    ) {
        scope.launch {
            setConversationLock(threadId, locked)
            if (locked) session.unlock(threadId)
        }
    }

    /** Включает защиту приложения с новым PIN и сразу запирает диалог. */
    fun enableAppLockAndLock(
        threadId: Long,
        pin: String,
    ) {
        scope.launch {
            setAppLock(enabled = true, pin = pin)
            setConversationLock(threadId, locked = true)
            session.unlock(threadId)
        }
    }

    fun unlock(threadId: Long) {
        session.unlock(threadId)
    }

    fun isUnlocked(threadId: Long): Boolean = session.isUnlocked(threadId)
}

/** Замок открытого диалога: закрыт ли он и чем его открыть. */
data class ChatLockState(
    val ready: Boolean = false,
    val locked: Boolean = false,
    val unlocked: Boolean = false,
    val appLockEnabled: Boolean = false,
    val pinHash: String = "",
    val biometricsEnabled: Boolean = false,
) {
    /** Вместо переписки нужно показать экран ввода PIN или биометрии. */
    val gateVisible: Boolean
        get() = ready && locked && !unlocked && appLockEnabled && pinHash.isNotEmpty()
}

private fun chatLockStateOf(
    threadId: Long?,
    snapshot: ChatLockSnapshot?,
): ChatLockState {
    if (snapshot == null) return ChatLockState()
    return ChatLockState(
        ready = true,
        locked = threadId != null && snapshot.flags.isLocked(threadId),
        unlocked =
            threadId != null &&
                (snapshot.lockedListUnlocked || threadId in snapshot.unlockedIds),
        appLockEnabled = snapshot.security.appLockEnabled,
        pinHash = snapshot.security.pinHash,
        biometricsEnabled = snapshot.security.appLockBiometrics,
    )
}

/** Отправляет SMS каждому адресату по очереди; первый отказ сохраняется для снекбара. */
private suspend fun dispatchSms(
    current: ChatTarget,
    address: String,
    body: String,
    effectiveSim: Int?,
    sendMessageUseCase: SendMessageUseCase,
): SendOutcome {
    var firstQueued: SendMessageResult.Queued? = null
    var rejection: SendFailureReason? = null
    for (recipient in listOf(address) + current.extraAddresses) {
        val thread = if (recipient == address) current.threadId else null
        when (val result = sendMessageUseCase(thread, recipient, body, effectiveSim)) {
            is SendMessageResult.Queued -> if (firstQueued == null) firstQueued = result
            is SendMessageResult.Rejected -> if (rejection == null) rejection = result.reason
        }
    }
    return SendOutcome(firstQueued = firstQueued, rejection = rejection)
}

/** MMS при вложениях или теме, иначе SMS; групповая MMS уходит одним PDU на все адреса. */
private suspend fun dispatchDraft(
    current: ChatTarget,
    address: String,
    body: String,
    files: List<MmsAttachmentDraft>,
    title: String,
    effectiveSim: Int?,
    sendMmsUseCase: SendMmsUseCase,
    sendMessageUseCase: SendMessageUseCase,
): SendOutcome =
    if (files.isNotEmpty() || title.isNotBlank()) {
        val result =
            sendMmsUseCase(
                current.threadId,
                listOf(address) + current.extraAddresses,
                body,
                title,
                files,
                effectiveSim,
            )
        when (result) {
            is SendMessageResult.Queued -> SendOutcome(firstQueued = result)
            is SendMessageResult.Rejected -> SendOutcome(rejection = result.reason)
        }
    } else {
        dispatchSms(current, address, body, effectiveSim, sendMessageUseCase)
    }

private data class ChatExtras(
    val forwardTargets: List<ConversationSummary>,
    val templates: List<MessageTemplate>,
    val scheduled: List<ScheduledMessage>,
    val replyTo: Message?,
    val firstUnreadKey: String?,
    val flags: ConversationFlags?,
    val lockSnapshot: ChatLockSnapshot?,
)

/** Приводит параметры открытия чата к каноническому виду: без пустых адресов и дублей. */
private fun chatTargetOf(
    threadId: Long?,
    address: String?,
    title: String,
    contactId: Long?,
    extraAddresses: List<String>,
): ChatTarget {
    val normalizedThreadId = threadId?.takeIf { it > 0 }
    val normalizedAddress = address?.trim()?.takeIf { it.isNotBlank() }
    val extras =
        extraAddresses
            .map { it.trim() }
            .filter { it.isNotBlank() && it != normalizedAddress }
            .distinct()
    return ChatTarget(
        threadId = normalizedThreadId,
        address = normalizedAddress,
        title = title.takeIf { it.isNotBlank() } ?: address.orEmpty(),
        contactId = contactId,
        extraAddresses = extras,
    )
}

private data class ComposerState(
    val draft: String = "",
    val attachments: List<MmsAttachmentDraft> = emptyList(),
    val isAttaching: Boolean = false,
    val subject: String = "",
    val subjectVisible: Boolean = false,
)

/** Почему выбранное вложение не попало в исходящую MMS. */
enum class AttachmentRejectReason {
    TOO_LARGE,
    TOO_MANY,
    FAILED,
}

sealed interface ChatEvent {
    data class SendFailed(
        val reason: SendFailureReason,
    ) : ChatEvent

    /** Асинхронный провал: строка из «Отправляется» перешла в «Не отправлено». */
    data class Failed(
        val message: Message,
    ) : ChatEvent

    data class AttachmentRejected(
        val reason: AttachmentRejectReason,
    ) : ChatEvent

    data object MessageNotDeleted : ChatEvent
}

data class ChatUiState(
    val threadId: Long? = null,
    val address: String = "",
    val title: String = "",
    val contactId: Long? = null,
    val content: Loadable<List<Message>> = Loadable.Empty,
    val draft: String = "",
    val isSending: Boolean = false,
    val event: ChatEvent? = null,
    val sims: List<SimInfo> = emptyList(),
    /** Итоговая SIM для отправки: выбор диалога → SIM из настроек → системная. */
    val selectedSimId: Int? = null,
    /** Явный выбор SIM для этого диалога; `null` — следовать SIM по умолчанию. */
    val chosenSimId: Int? = null,
    /** SIM по умолчанию из настроек, если она активна. */
    val defaultSimId: Int? = null,
    /** Активные диалоги для листа «Переслать в…». */
    val forwardTargets: List<ConversationSummary> = emptyList(),
    /** Шаблоны быстрых ответов для композера. */
    val templates: List<MessageTemplate> = emptyList(),
    /** Отложенные SMS (экран показывает относящиеся к открытому диалогу). */
    val scheduled: List<ScheduledMessage> = emptyList(),
    /** Размер текста сообщений из настроек. */
    val chatTextSize: ChatTextSize = ChatTextSize.NORMAL,
    /** Вложения, подготовленные к отправке в исходящей MMS. */
    val attachments: List<MmsAttachmentDraft> = emptyList(),
    /** Идёт чтение и сжатие выбранных файлов. */
    val isAttaching: Boolean = false,
    /** Тема исходящей MMS (пусто — не задана). */
    val subject: String = "",
    /** Показывать поле темы, даже пока нет вложений. */
    val subjectVisible: Boolean = false,
    /** Ключи сообщений, помеченных звёздочкой (`sms-<id>` / `mms-<id>`). */
    val starredKeys: Set<String> = emptySet(),
    /** Ключи закреплённых сообщений, сначала самые свежие. */
    val pinnedKeys: List<String> = emptyList(),
    /** Сообщение, на которое пользователь отвечает цитатой; `null` — обычный ввод. */
    val replyTo: Message? = null,
    /** Ключ первого непрочитанного входящего на момент открытия чата. */
    val firstUnreadKey: String? = null,
    /** Свой звук уведомлений диалога; `null` — звук по умолчанию. */
    val chatSoundUri: String? = null,
    /** Включена ли вибрация уведомлений этого диалога. */
    val chatVibration: Boolean = true,
    /** Включён ли беззвучный режим этого диалога (постоянный или временный). */
    val chatMuted: Boolean = false,
    /** До какого времени действует временный мьют; 0 — постоянный или выключен. */
    val chatMuteUntilMillis: Long = 0L,
    /** До какого времени чат отложен; 0 — не отложен. */
    val chatSnoozedUntilMillis: Long = 0L,
    /** Скрыт ли текст сообщений этого чата в уведомлениях. */
    val chatHidePreview: Boolean = false,
    /** Включён ли автоответ в этом чате (глобальная настройка плюс локальный флаг). */
    val chatAutoReply: Boolean = true,
    /** Свой текст автоответа для этого чата; пусто — берётся общий из настроек. */
    val chatAutoReplyText: String = "",
    /** Замок диалога: закрыт ли он и чем открывается. */
    val lock: ChatLockState = ChatLockState(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions", "LargeClass") // Чат: отправка, вложения, замок и звук в одном состоянии.
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ChatViewModel(
    private val observeMessages: ObserveMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val sendMmsUseCase: SendMmsUseCase,
    private val buildContactVCard: BuildContactVCardUseCase,
    private val loadMmsAttachment: LoadMmsAttachmentUseCase,
    private val retryMessageUseCase: RetryMessageUseCase,
    private val deleteMessageUseCase: DeleteMessageUseCase,
    private val markConversationRead: MarkConversationReadUseCase,
    private val markConversationUnread: MarkConversationUnreadUseCase,
    private val observeConversationList: ObserveConversationListUseCase,
    observeTemplates: ObserveTemplatesUseCase,
    observeScheduled: ObserveScheduledMessagesUseCase,
    private val addScheduledMessage: AddScheduledMessageUseCase,
    private val cancelScheduledMessage: CancelScheduledMessageUseCase,
    private val alarmScheduler: ScheduledSendAlarmScheduler,
    private val loadDraft: LoadDraftUseCase,
    private val saveDraft: SaveDraftUseCase,
    private val clearDraft: ClearDraftUseCase,
    scheduledAttachmentFiles: ScheduledAttachmentFiles,
    private val loadSims: LoadSimsUseCase,
    private val loadSystemDefaultSim: LoadSystemDefaultSimUseCase,
    private val loadSimChoice: LoadSimChoiceUseCase,
    private val saveSimChoice: SaveSimChoiceUseCase,
    observeSettings: ObserveSettingsUseCase,
    observeStarredKeys: ObserveStarredKeysUseCase,
    private val setMessageStarred: SetMessageStarredUseCase,
    observePinnedKeys: ObservePinnedKeysUseCase,
    setMessagePinned: SetMessagePinnedUseCase,
    observeConversationFlags: ObserveConversationFlagsUseCase,
    observeSecurity: ObserveSecurityUseCase,
    setConversationSound: SetConversationSoundUseCase,
    setConversationVibration: SetConversationVibrationUseCase,
    private val setConversationMuted: SetConversationMutedUseCase,
    private val setConversationMutedUntil: SetConversationMutedUntilUseCase,
    private val setConversationAutoReply: SetConversationAutoReplyUseCase,
    private val setConversationAutoReplyText: SetConversationAutoReplyTextUseCase,
    private val setConversationHidePreview: SetConversationHidePreviewUseCase,
    snoozedUntil: SetConversationSnoozedUntilUseCase,
    clearSnooze: ClearConversationSnoozeUseCase,
    snoozeScheduler: SnoozeAlarmScheduler,
    private val setConversationLock: SetConversationLockUseCase,
    private val setAppLock: SetAppLockUseCase,
    setSpamAddress: SetSpamAddressUseCase,
    chatLockSession: ChatLockSession,
) : ViewModel() {
    private val target = MutableStateFlow<ChatTarget?>(null)
    private val settings: StateFlow<AppSettings> =
        observeSettings().stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AppSettings(),
        )
    private val composerDraft = ChatComposerDraft(loadMmsAttachment) { settings.value.mmsQuality }
    private val isSending = MutableStateFlow(false)
    private val event = MutableStateFlow<ChatEvent?>(null)
    private val refreshTrigger = MutableStateFlow(0)
    private val sims = MutableStateFlow<List<SimInfo>>(emptyList())
    private val systemDefaultSimId = MutableStateFlow<Int?>(null)
    private val chosenSimId = MutableStateFlow<Int?>(null)
    private val forwardTargets = MutableStateFlow<List<ConversationSummary>>(emptyList())
    private val templates = MutableStateFlow<List<MessageTemplate>>(emptyList())
    private val scheduled = MutableStateFlow<List<ScheduledMessage>>(emptyList())
    private val reply = ChatReplyState()
    private val unread = ChatUnreadTracker()
    private val notificationStyle =
        ChatNotificationStyle(viewModelScope, observeConversationFlags, setConversationSound, setConversationVibration)
    private val muteController =
        ChatMuteController(viewModelScope, setConversationMuted, setConversationMutedUntil) { target.value?.threadId }
    private val snoozeController =
        ConversationSnoozeController(viewModelScope, snoozedUntil, clearSnooze, snoozeScheduler)
    private val spamReporter = ChatSpamReporter(viewModelScope, setSpamAddress) { target.value?.address }
    private val lockObserver =
        ChatLockObserver(viewModelScope, observeConversationFlags, observeSecurity, chatLockSession)
    private val lockController =
        ChatLockController(viewModelScope, chatLockSession, setConversationLock, setAppLock)
    private val readTracker =
        ChatReadTracker(
            viewModelScope,
            composerDraft,
            saveDraft,
            markConversationRead,
            notificationStyle,
            lockController,
        )
    private val starred = ChatStarredState(viewModelScope, observeStarredKeys, setMessageStarred)
    private val pinned = ChatPinnedState(viewModelScope, observePinnedKeys, setMessagePinned)
    private val scheduledDrafts =
        ChatScheduledDraft(
            scope = viewModelScope,
            alarmScheduler = alarmScheduler,
            addScheduledMessage = addScheduledMessage,
            cancelScheduledMessage = cancelScheduledMessage,
            clearDraft = clearDraft,
            attachmentFiles = scheduledAttachmentFiles,
        )
    private val draftScheduler =
        ChatDraftScheduler(
            composerDraft = composerDraft,
            scheduledDrafts = scheduledDrafts,
            resolveSim = { resolveEffectiveSim(chosenSimId.value, settings.value.defaultSimId, sims.value) },
            currentTarget = { target.value },
        )

    /**
     * Единственный поток сообщений открытого чата: побочные эффекты (ошибки отправки,
     * отметка о прочтении) идут здесь же, а не в отдельном коллекторе. Пока экран чата
     * не подписан, поток не держит загрузки в фоне.
     */
    private val messageContent: StateFlow<Loadable<List<Message>>> =
        combine(target, refreshTrigger) { current, _ -> current?.threadId }
            .distinctUntilChanged()
            .flatMapLatest { threadId -> messagesOf(threadId) }
            .onEach(::onMessageContent)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), Loadable.Loading)

    private fun messagesOf(threadId: Long?): Flow<Loadable<List<Message>>> =
        if (threadId == null) {
            flowOf(Loadable.Empty)
        } else {
            observeMessages(threadId)
                .map<List<Message>, Loadable<List<Message>>> {
                    if (it.isEmpty()) Loadable.Empty else Loadable.Content(it)
                }.onStart { emit(Loadable.Loading) }
                .catch { emit(Loadable.Error(it)) }
        }

    private fun onMessageContent(content: Loadable<List<Message>>) {
        when (content) {
            is Loadable.Content -> {
                failureTracker.track(content.data) { message -> event.value = ChatEvent.Failed(message) }
                unread.onMessages(target.value?.threadId, content.data, readTracker::markReadOnOpen)
            }
            Loadable.Empty ->
                unread.onMessages(
                    target.value?.threadId,
                    emptyList(),
                    readTracker::markReadOnOpen,
                )
            else -> Unit
        }
    }

    private val failureTracker = ChatFailureTracker()

    init {
        viewModelScope.launch {
            observeTemplates()
                .catch { emit(emptyList()) }
                .collect { list -> templates.value = list }
        }
        viewModelScope.launch {
            observeScheduled()
                .catch { emit(emptyList()) }
                .collect { list -> scheduled.value = list }
        }
    }

    /** Подгружает список диалогов для листа «Переслать» по требованию, а не постоянно. */
    fun loadForwardTargets() {
        viewModelScope.launch {
            forwardTargets.value =
                runCatching { observeConversationList().first().active }
                    .getOrDefault(emptyList())
        }
    }

    private val composerState: Flow<ComposerState> =
        combine(
            composerDraft.draft,
            composerDraft.attachments,
            composerDraft.isAttaching,
            composerDraft.subject,
            composerDraft.subjectVisible,
        ) { text, files, attaching, title, showTitle ->
            ComposerState(
                draft = text,
                attachments = files,
                isAttaching = attaching,
                subject = title,
                subjectVisible = showTitle,
            )
        }

    private val conversationState: Flow<ChatUiState> =
        combine(
            target,
            messageContent,
            composerState,
            isSending,
            event,
        ) { current, content, composer, sending, pendingEvent ->
            ChatUiState(
                threadId = current?.threadId,
                address = current?.address.orEmpty(),
                title = current?.title.orEmpty(),
                contactId = current?.contactId,
                content = content,
                draft = composer.draft,
                isSending = sending,
                event = pendingEvent,
                attachments = composer.attachments,
                isAttaching = composer.isAttaching,
                subject = composer.subject,
                subjectVisible = composer.subjectVisible,
            )
        }

    val uiState: StateFlow<ChatUiState> =
        combine(
            combine(
                conversationState,
                combine(starred.keys, pinned.keys) { starredKeys, pinnedKeys -> starredKeys to pinnedKeys },
                combine(sims, systemDefaultSimId) { available, systemDefault -> available to systemDefault },
                chosenSimId,
                settings,
            ) { state, markers, simsPair, chosen, prefs ->
                val availableSims = simsPair.first
                state.copy(
                    sims = availableSims,
                    selectedSimId = resolveEffectiveSim(chosen, prefs.defaultSimId, availableSims),
                    chosenSimId = resolveSimChoice(chosen, availableSims),
                    defaultSimId = resolveDefaultSim(prefs.defaultSimId, simsPair.second, availableSims),
                    chatTextSize = prefs.chatTextSize,
                    starredKeys = markers.first,
                    pinnedKeys = markers.second,
                )
            },
            combine(
                combine(forwardTargets, templates) { targets, templateList -> targets to templateList },
                combine(scheduled, reply.target, unread.firstUnreadKey) { list, replyTarget, unreadKey ->
                    Triple(list, replyTarget, unreadKey)
                },
                notificationStyle.flags,
                lockObserver.snapshot,
            ) { (targets, templateList), (scheduledList, replyTarget, unreadKey), flags, lockSnapshot ->
                ChatExtras(targets, templateList, scheduledList, replyTarget, unreadKey, flags, lockSnapshot)
            },
        ) { state, extras ->
            state.copy(
                forwardTargets = extras.forwardTargets,
                templates = extras.templates,
                scheduled = extras.scheduled,
                replyTo = extras.replyTo,
                firstUnreadKey = extras.firstUnreadKey,
                chatSoundUri = extras.flags?.soundUris?.get(state.threadId),
                chatVibration = state.threadId?.let { id -> extras.flags?.isVibrationOff(id) != true } ?: true,
                chatMuted = state.threadId?.let { id -> extras.flags?.isMuted(id) == true } ?: false,
                chatMuteUntilMillis = state.threadId?.let { id -> extras.flags?.mutedUntilMillis?.get(id) ?: 0L } ?: 0L,
                chatSnoozedUntilMillis =
                    state.threadId?.let { id -> extras.flags?.snoozedUntilMillis?.get(id) ?: 0L } ?: 0L,
                chatHidePreview = state.threadId?.let { id -> extras.flags?.hidesPreview(id) == true } ?: false,
                chatAutoReply = state.threadId?.let { id -> extras.flags?.isAutoReplyOff(id) != true } ?: true,
                chatAutoReplyText = state.threadId?.let { id -> extras.flags?.autoReplyText(id).orEmpty() } ?: "",
                lock = chatLockStateOf(state.threadId, extras.lockSnapshot),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ChatUiState(),
        )

    /**
     * Открывает диалог, поднимает черновик и выбор SIM. Для нового номера
     * [threadId] равен `null`: после первой отправки провайдер создаст ветку,
     * и модель переключится на неё.
     */
    fun open(
        threadId: Long?,
        address: String?,
        title: String,
        contactId: Long?,
        prefill: String? = null,
        extraAddresses: List<String> = emptyList(),
    ) {
        val next = chatTargetOf(threadId, address, title, contactId, extraAddresses)
        if (target.value == next) {
            readTracker.applyPrefill(next, prefill)
            return
        }
        unread.onOpen(next.threadId)
        target.value = next
        event.value = null
        reply.cancel()
        composerDraft.clearAll()
        chosenSimId.value = null
        primeTarget(next, prefill)
    }

    /** Поднимает черновик (с пересылкой) и выбор SIM для только что открытого диалога. */
    private fun primeTarget(
        next: ChatTarget,
        prefill: String?,
    ) {
        val key = draftKey(next.threadId, next.address)
        viewModelScope.launch {
            val stored = loadDraft(key)
            // Пока читали диск, пользователь мог уже начать печатать — не затираем.
            if (target.value == next) {
                val merged = mergeDraftPrefill(stored, prefill)
                composerDraft.setDraft(merged)
                if (prefill != null && merged != stored) saveDraft(key, merged)
            }
        }
        viewModelScope.launch {
            val available = loadSims()
            val systemDefault = loadSystemDefaultSim()
            val stored = loadSimChoice(simKey(next.threadId, next.address))
            if (target.value == next) {
                sims.value = available
                systemDefaultSimId.value = systemDefault
                chosenSimId.value = stored
            }
        }
    }

    /** Начинает ответ на сообщение: при отправке его текст попадёт в цитату. */
    fun startReply(message: Message) = reply.start(message)

    fun cancelReply() = reply.cancel()

    /** Выбирает свой звук уведомлений диалога; `null` возвращает звук по умолчанию. */
    fun setChatSound(uri: String?) {
        target.value?.threadId?.let { threadId -> notificationStyle.setSoundUri(threadId, uri) }
    }

    /** Включает или выключает вибрацию уведомлений этого диалога. */
    fun setChatVibration(enabled: Boolean) {
        target.value?.threadId?.let { threadId -> notificationStyle.setVibration(threadId, enabled) }
    }

    /** Скрывает или показывает текст уведомлений этого диалога в шторке. */
    fun setChatHidePreview(hidden: Boolean) {
        val threadId = target.value?.threadId ?: return
        viewModelScope.launch { setConversationHidePreview(threadId, hidden) }
    }

    /** Включает или выключает автоответ в этом диалоге, не меняя глобальную настройку. */
    fun setChatAutoReply(enabled: Boolean) {
        val threadId = target.value?.threadId ?: return
        viewModelScope.launch { setConversationAutoReply(threadId, enabled) }
    }

    /** Свой текст автоответа для этого диалога; пустой возвращает общий текст настроек. */
    fun setChatAutoReplyText(text: String) {
        val threadId = target.value?.threadId ?: return
        viewModelScope.launch { setConversationAutoReplyText(threadId, text) }
    }

    /** Беззвучный режим чата навсегда или его отключение. */
    fun setChatMuted(muted: Boolean) = muteController.setMuted(muted)

    /** Временный беззвучный режим на [durationMillis]; по истечении звук вернётся сам. */
    fun muteChatFor(durationMillis: Long) = muteController.muteFor(durationMillis)

    /** Откладывает открытый чат до [untilMillis]: он скроется из списка и вернётся сам. */
    fun snoozeChatUntil(untilMillis: Long) = snoozeController.snooze(target.value?.threadId, untilMillis)

    /** Досрочно возвращает отложенный открытый чат в список. */
    fun wakeChat() = target.value?.threadId?.let(snoozeController::wake)

    /** Помечает адрес открытого чата спамом: переписка уходит в папку «Спам». */
    fun markAsSpam() = spamReporter.mark()

    /** Ставит или снимает замок открытого диалога; текущий сеанс остаётся открытым. */
    fun setChatLocked(locked: Boolean) {
        val threadId = target.value?.threadId ?: return
        lockController.setLocked(threadId, locked)
    }

    /** Включает защиту приложения с новым PIN и сразу запирает открытый диалог. */
    fun enableAppLockAndLock(pin: String) {
        val threadId = target.value?.threadId ?: return
        lockController.enableAppLockAndLock(threadId, pin)
    }

    /** PIN или биометрия пройдены: диалог открыт до конца сеанса, переписка читается. */
    fun unlockChat() {
        val threadId = target.value?.threadId ?: return
        lockController.unlock(threadId)
        markRead()
    }

    fun onDraftChange(value: String) {
        composerDraft.setDraft(value)
        val current = target.value ?: return
        val key = draftKey(current.threadId, current.address)
        viewModelScope.launch { saveDraft(key, value) }
    }

    /** Читает выбранные файлы во вложения MMS, соблюдая лимиты count и payload. */
    fun addAttachments(uris: List<String>) {
        if (uris.isEmpty() || composerDraft.isAttaching.value) return
        val opened = target.value
        viewModelScope.launch {
            val rejected = composerDraft.loadAttachments(uris) { target.value == opened }
            if (rejected != null) event.value = ChatEvent.AttachmentRejected(rejected)
        }
    }

    /** Добавляет голосовую заметку, сохраняя её длительность для подписи чипа. */
    fun addVoiceAttachment(
        uri: String,
        durationSeconds: Int,
    ) {
        if (composerDraft.isAttaching.value) return
        val opened = target.value
        viewModelScope.launch {
            val rejected =
                composerDraft.loadAttachments(
                    listOf(uri),
                    durationSeconds = durationSeconds,
                ) { target.value == opened }
            if (rejected != null) event.value = ChatEvent.AttachmentRejected(rejected)
        }
    }

    /** Читает контакт по URI из системного выбора и добавляет его vCard-вложением в черновик. */
    fun addContactVCard(uri: String) {
        val opened = target.value ?: return
        if (composerDraft.isAttaching.value) return
        viewModelScope.launch {
            val attachment = buildContactVCard(uri)
            if (target.value != opened) return@launch
            val rejected =
                if (attachment == null) {
                    AttachmentRejectReason.FAILED
                } else {
                    composerDraft.addAttachment(attachment)
                }
            if (rejected != null) event.value = ChatEvent.AttachmentRejected(rejected)
        }
    }

    fun removeAttachment(index: Int) {
        composerDraft.removeAttachment(index)
    }

    fun onSubjectChange(value: String) {
        composerDraft.setSubject(value)
    }

    fun showSubjectField() {
        composerDraft.showSubject()
    }

    fun hideSubjectField() {
        composerDraft.hideSubject()
    }

    /** Выбор SIM для текущего диалога: `null` — следовать SIM по умолчанию из настроек. */
    fun chooseSim(subscriptionId: Int?) {
        val current = target.value ?: return
        chosenSimId.value = subscriptionId
        val key = simKey(current.threadId, current.address)
        viewModelScope.launch { saveSimChoice(key, subscriptionId) }
    }

    fun send() {
        val current = target.value
        val address = current?.address
        if (current == null || address == null) return
        val files = composerDraft.attachments.value
        val title = composerDraft.subject.value
        val hasContent = composerDraft.draft.value.isNotBlank() || files.isNotEmpty() || title.isNotBlank()
        if (isSending.value || composerDraft.isAttaching.value || !hasContent) return
        viewModelScope.launch {
            isSending.value = true
            val key = draftKey(current.threadId, address)
            val chosenSim = chosenSimId.value
            val effectiveSim = resolveEffectiveSim(chosenSim, settings.value.defaultSimId, sims.value)
            val body = reply.bodyFor(composerDraft.draft.value)
            val outcome =
                dispatchDraft(current, address, body, files, title, effectiveSim, sendMmsUseCase, sendMessageUseCase)
            applySendOutcome(current, address, key, chosenSim, outcome.firstQueued)
            if (outcome.rejection != null) event.value = ChatEvent.SendFailed(outcome.rejection)
            isSending.value = false
        }
    }

    private suspend fun applySendOutcome(
        current: ChatTarget,
        address: String,
        key: String,
        chosenSim: Int?,
        queued: SendMessageResult.Queued?,
    ) {
        if (queued == null) return
        reply.cancel()
        composerDraft.clearAll()
        clearDraft(key)
        if (target.value?.threadId == null) {
            target.value =
                current.copy(
                    threadId = queued.threadId,
                    title = if (current.extraAddresses.isNotEmpty()) address else current.title,
                    extraAddresses = emptyList(),
                )
            // Явный выбор SIM для нового диалога переносим на созданную ветку.
            if (chosenSim != null) saveSimChoice(simKey(queued.threadId, null), chosenSim)
        } else if (current.extraAddresses.isNotEmpty()) {
            target.value = current.copy(extraAddresses = emptyList())
        }
        readTracker.markRead(queued.threadId)
    }

    /** Повторная отправка упавшего сообщения: строка провайдера возвращается в outbox. */
    fun retry(message: Message) {
        val effectiveSim = resolveEffectiveSim(chosenSimId.value, settings.value.defaultSimId, sims.value)
        viewModelScope.launch {
            when (val result = retryMessageUseCase(message, effectiveSim)) {
                is SendMessageResult.Queued -> Unit
                is SendMessageResult.Rejected -> event.value = ChatEvent.SendFailed(result.reason)
            }
        }
    }

    /** Повторяет все неудачные исходящие сообщения открытого диалога. */
    fun retryAllFailed() {
        val failed =
            (uiState.value.content as? Loadable.Content)
                ?.data
                .orEmpty()
                .filter { message ->
                    message.isOutgoing && message.status == MessageStatus.FAILED
                }
        if (failed.isEmpty()) return
        val effectiveSim = resolveEffectiveSim(chosenSimId.value, settings.value.defaultSimId, sims.value)
        viewModelScope.launch {
            var rejection: SendFailureReason? = null
            for (message in failed) {
                val result = retryMessageUseCase(message, effectiveSim)
                if (result is SendMessageResult.Rejected && rejection == null) rejection = result.reason
            }
            rejection?.let { reason -> event.value = ChatEvent.SendFailed(reason) }
        }
    }

    /** Ставит или снимает звёздочку избранного у сообщения. */
    fun toggleStarred(message: Message) {
        starred.toggle(message)
    }

    /** Закрепляет сообщение (видно плашкой над лентой) или открепляет его. */
    fun togglePinned(message: Message) {
        pinned.toggle(message)
    }

    fun deleteMessage(message: Message) {
        viewModelScope.launch {
            if (deleteMessageUseCase(message)) {
                starred.clear(message.stableKey)
                pinned.clear(message.stableKey)
            } else {
                event.value = ChatEvent.MessageNotDeleted
            }
        }
    }

    /** Пакетное удаление выбранных сообщений из режима выбора. */
    fun deleteMessages(messages: List<Message>) {
        if (messages.isEmpty()) return
        viewModelScope.launch {
            val results = messages.map { message -> deleteMessageUseCase(message) to message }
            results.filter { (deleted, _) -> deleted }.forEach { (_, message) ->
                starred.clear(message.stableKey)
                pinned.clear(message.stableKey)
            }
            if (results.any { (deleted, _) -> !deleted }) event.value = ChatEvent.MessageNotDeleted
        }
    }

    /** Отмечает ветку прочитанной; вызывается, когда переписка показана на экране. */
    fun markRead() {
        val threadId = target.value?.threadId ?: return
        unread.requestMarkRead(threadId, readTracker::markRead)
    }

    fun refresh() {
        refreshTrigger.value += 1
    }

    fun onEventHandled() {
        event.value = null
    }

    /** Откладывает текущий черновик на [delayMillis] от текущего момента. */
    fun scheduleDraft(delayMillis: Long) = draftScheduler.scheduleAfter(delayMillis)

    /** Откладывает текущий черновик на конкретное время: запись в хранилище + будильник. */
    fun scheduleDraftAt(
        sendAtMillis: Long,
        repeat: RepeatRule = RepeatRule.NONE,
        repeatDays: Set<DayOfWeek> = emptySet(),
    ) = draftScheduler.scheduleAt(sendAtMillis, repeat, repeatDays)

    fun cancelScheduled(id: String) = draftScheduler.cancel(id)

    /** Возвращает отменённое отложенное сообщение (действие Undo в снекбаре). */
    fun restoreScheduled(message: ScheduledMessage) = draftScheduler.restore(message)

    /** «Отметить непрочитанным» из меню чата: возвращает ветку непрочитанной и уводит в список. */
    fun markUnreadAndClose(onDone: () -> Unit) {
        val threadId = target.value?.threadId
        viewModelScope.launch {
            if (threadId != null) markConversationUnread(threadId)
            onDone()
        }
    }
}

private const val STOP_TIMEOUT_MILLIS = 5_000L
