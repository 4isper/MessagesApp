package com.m4isper.messagesapp.presentation.scheduled

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadMmsAttachmentUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import com.m4isper.messagesapp.presentation.chat.ScheduledSendAlarmScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Экран «Отложенные сообщения»: очередь ближайших отправок и отмена. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ScheduledViewModel(
    observeScheduled: ObserveScheduledMessagesUseCase,
    private val cancelScheduled: CancelScheduledMessageUseCase,
    private val updateScheduled: UpdateScheduledMessageUseCase,
    private val alarmScheduler: ScheduledSendAlarmScheduler,
    private val loadSims: LoadSimsUseCase,
    private val loadMmsAttachment: LoadMmsAttachmentUseCase,
    private val attachmentFiles: ScheduledAttachmentFiles,
    private val observeSettings: ObserveSettingsUseCase,
) : ViewModel() {
    private val _sims = MutableStateFlow<List<SimInfo>>(emptyList())

    /** Активные SIM: в диалоге правки можно сменить карту для отправки. */
    val sims: StateFlow<List<SimInfo>> = _sims

    init {
        viewModelScope.launch { _sims.value = runCatching { loadSims() }.getOrDefault(emptyList()) }
    }

    /** Ближайшие к отправке — первыми. */
    val uiState: StateFlow<List<ScheduledMessage>> =
        observeScheduled()
            .map { messages -> messages.sortedBy { it.sendAtMillis } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    fun cancel(id: String) {
        alarmScheduler.cancel(id)
        viewModelScope.launch { cancelScheduled(id) }
    }

    /** Меняет текст и время отправки и переставляет будильник; при сбое возвращает старый. */
    fun update(updated: ScheduledMessage) {
        if ((updated.body.isBlank() && !updated.isMms) || updated.sendAtMillis <= 0L) return
        val previous = uiState.value.firstOrNull { it.id == updated.id } ?: return
        alarmScheduler.cancel(previous.id)
        viewModelScope.launch {
            if (updateScheduled(updated)) {
                alarmScheduler.schedule(updated)
            } else {
                alarmScheduler.schedule(previous)
            }
        }
    }

    /** Добавляет выбранный файл к отложенной MMS с учётом лимитов; итог — в [onResult]. */
    fun addAttachment(
        messageId: String,
        uri: String,
        onResult: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch { onResult(attach(messageId, uri)) }
    }

    /** Убирает вложение; если не остаётся ни текста, ни темы, ни вложений — запись не меняется. */
    fun removeAttachment(
        messageId: String,
        filePath: String,
    ) {
        val current = uiState.value.firstOrNull { it.id == messageId } ?: return
        val remaining = current.attachments.filterNot { it.filePath == filePath }
        val updated = current.copy(attachments = remaining)
        if (updated.body.isNotBlank() || updated.subject.isNotBlank() || remaining.isNotEmpty()) update(updated)
    }

    private suspend fun attach(
        messageId: String,
        uri: String,
    ): Boolean {
        val current = uiState.value.firstOrNull { it.id == messageId }
        val draft =
            current
                ?.let { loadMmsAttachment(uri, observeSettings().first().mmsQuality) }
                ?.let { it as? MmsAttachmentLoad.Loaded }
                ?.attachment
        val payload =
            if (current != null && draft != null) {
                current.attachments.sumOf { it.sizeBytes } + MmsLimits.payloadBytes(current.body, listOf(draft))
            } else {
                0L
            }
        val fits =
            current != null &&
                draft != null &&
                current.attachments.size < MmsLimits.MAX_ATTACHMENTS &&
                MmsLimits.fits(payload)
        val saved = if (fits && draft != null) attachmentFiles.saveOne(messageId, draft) else null
        return if (current != null && saved != null) {
            update(current.copy(attachments = current.attachments + saved))
            true
        } else {
            false
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
