package com.m4isper.messagesapp.presentation.scheduled

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveScheduledMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import com.m4isper.messagesapp.presentation.chat.ScheduledSendAlarmScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
