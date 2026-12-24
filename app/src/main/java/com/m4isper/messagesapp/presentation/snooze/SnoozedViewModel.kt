package com.m4isper.messagesapp.presentation.snooze

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SnoozedUiState(
    val content: Loadable<List<ConversationSummary>> = Loadable.Loading,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SnoozedViewModel(
    observeConversationList: ObserveConversationListUseCase,
    observeDrafts: ObserveDraftsUseCase,
    setSnoozedUntil: SetConversationSnoozedUntilUseCase,
    clearSnooze: ClearConversationSnoozeUseCase,
    private val deleteConversationUseCase: DeleteConversationUseCase,
    scheduler: SnoozeAlarmScheduler,
) : ViewModel() {
    private val controller =
        ConversationSnoozeController(viewModelScope, setSnoozedUntil, clearSnooze, scheduler)

    private val snoozed: Flow<Loadable<List<ConversationSummary>>> =
        observeConversationList()
            .map<ConversationList, Loadable<List<ConversationSummary>>> { list ->
                if (list.snoozed.isEmpty()) Loadable.Empty else Loadable.Content(list.snoozed)
            }.onStart { emit(Loadable.Loading) }
            .catch { emit(Loadable.Error(it)) }

    val uiState: StateFlow<SnoozedUiState> =
        combine(snoozed, observeDrafts()) { content, drafts ->
            val visible =
                if (content is Loadable.Content) {
                    val rows = content.data.withDraftSnippets(drafts)
                    if (rows.isEmpty()) Loadable.Empty else Loadable.Content(rows)
                } else {
                    content
                }
            SnoozedUiState(content = visible)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SnoozedUiState(),
        )

    /** Возвращает чат в список: открытие отложенного диалога снимает отложку. */
    fun wake(threadId: Long) = controller.wake(threadId)

    fun deleteConversation(threadId: Long) {
        viewModelScope.launch { deleteConversationUseCase(threadId) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
