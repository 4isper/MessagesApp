package com.m4isper.messagesapp.presentation.locked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSecurityUseCase
import com.m4isper.messagesapp.presentation.common.DeleteWindow
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.PendingDelete
import com.m4isper.messagesapp.presentation.security.ChatLockSession
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

sealed interface LockedEvent {
    data class Deleted(
        val threadId: Long,
    ) : LockedEvent

    data object DeleteFailed : LockedEvent
}

data class LockedUiState(
    /** Защита и список прочитаны: до этого экран ждёт, чтобы не мигнуть закрытыми чатами. */
    val ready: Boolean = false,
    val content: Loadable<List<ConversationSummary>> = Loadable.Loading,
    val unlocked: Boolean = false,
    val appLockEnabled: Boolean = false,
    val pinHash: String = "",
    val biometricsEnabled: Boolean = false,
    val event: LockedEvent? = null,
    val deleteWindow: DeleteWindow? = null,
    /** Диалоги, восстановленные отменой удаления: список должен показать их на экране. */
    val revealThreadIds: Set<Long> = emptySet(),
)

private data class LockedTransient(
    val event: LockedEvent?,
    val window: DeleteWindow?,
    val revealThreadIds: Set<Long>,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class LockedViewModel(
    observeConversationList: ObserveConversationListUseCase,
    observeSecurity: ObserveSecurityUseCase,
    observeDrafts: ObserveDraftsUseCase,
    deleteConversationUseCase: DeleteConversationUseCase,
    private val session: ChatLockSession,
) : ViewModel() {
    private val event = MutableStateFlow<LockedEvent?>(null)
    private val reveal = MutableStateFlow<Set<Long>>(emptySet())
    private val pendingDelete =
        PendingDelete(
            scope = viewModelScope,
            deleteConversation = { threadId -> deleteConversationUseCase(threadId) },
            onFailure = { event.value = LockedEvent.DeleteFailed },
        )

    private val locked: Flow<Loadable<List<ConversationSummary>>> =
        observeConversationList()
            .map<ConversationList, Loadable<List<ConversationSummary>>> { list ->
                if (list.locked.isEmpty()) Loadable.Empty else Loadable.Content(list.locked)
            }.onStart { emit(Loadable.Loading) }
            .catch { emit(Loadable.Error(it)) }

    private val transient: Flow<LockedTransient> =
        combine(event, pendingDelete.window, reveal) { pendingEvent, window, revealIds ->
            LockedTransient(pendingEvent, window, revealIds)
        }

    val uiState: StateFlow<LockedUiState> =
        combine(
            locked,
            observeSecurity().catch { emit(AppSecurity()) },
            session.lockedListUnlocked,
            observeDrafts(),
            transient,
        ) { content, security, unlocked, drafts, transientState ->
            val pendingEvent = transientState.event
            val window = transientState.window
            val pendingIds = window?.threadIds.orEmpty()
            val visible =
                if (content is Loadable.Content) {
                    val rows = content.data.filterNot { it.threadId in pendingIds }.withDraftSnippets(drafts)
                    if (rows.isEmpty()) Loadable.Empty else Loadable.Content(rows)
                } else {
                    content
                }
            LockedUiState(
                ready = true,
                content = visible,
                // Без защиты приложения замков быть не может: экран не должен стать тупиком.
                unlocked = unlocked || !security.appLockEnabled,
                appLockEnabled = security.appLockEnabled,
                pinHash = security.pinHash,
                biometricsEnabled = security.appLockBiometrics,
                event = pendingEvent,
                deleteWindow = window,
                revealThreadIds = transientState.revealThreadIds,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LockedUiState(),
        )

    /** PIN или биометрия пройдены: до конца сеанса открыты экран и все закрытые чаты. */
    fun unlock() {
        session.unlockLockedList()
    }

    /** Скрывает диалог сразу и запускает окно отмены: провайдер чистится по таймеру. */
    fun deleteConversation(threadId: Long) {
        if (pendingDelete.stage(threadId)) event.value = LockedEvent.Deleted(threadId)
    }

    fun undoDelete() {
        reveal.value = pendingDelete.undo()
    }

    /** Список прокрутил восстановленный отменой диалог в зону видимости. */
    fun onRevealHandled() {
        reveal.value = emptySet()
    }

    fun deleteWindowClosed() {
        pendingDelete.windowClosed()
    }

    fun onEventHandled() {
        event.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
