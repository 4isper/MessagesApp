package com.m4isper.messagesapp.presentation.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ConversationsEvent {
    data class Deleted(
        val threadId: Long,
    ) : ConversationsEvent

    data object DeleteFailed : ConversationsEvent

    data object Archived : ConversationsEvent

    data object Blocked : ConversationsEvent
}

data class ConversationsUiState(
    val query: String = "",
    val content: Loadable<ConversationList> = Loadable.Loading,
    val event: ConversationsEvent? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ConversationsViewModel(
    private val observeConversationList: ObserveConversationListUseCase,
    private val deleteConversationUseCase: DeleteConversationUseCase,
    private val setConversationArchived: SetConversationArchivedUseCase,
    private val blockConversationUseCase: BlockConversationUseCase,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val refreshTrigger = MutableStateFlow(0)
    private val event = MutableStateFlow<ConversationsEvent?>(null)

    private val conversations: Flow<Loadable<ConversationList>> =
        refreshTrigger.flatMapLatest {
            observeConversationList()
                .map<ConversationList, Loadable<ConversationList>> { Loadable.Content(it) }
                .onStart { emit(Loadable.Loading) }
                .catch { emit(Loadable.Error(it)) }
        }

    val uiState: StateFlow<ConversationsUiState> =
        combine(conversations, query, event) { content, currentQuery, pendingEvent ->
            val filtered =
                when (content) {
                    is Loadable.Content ->
                        Loadable.Content(
                            content.data.copy(active = filterConversations(content.data.active, currentQuery)),
                        )
                    else -> content
                }
            ConversationsUiState(query = currentQuery, content = filtered, event = pendingEvent)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ConversationsUiState(),
        )

    fun onQueryChange(value: String) {
        query.value = value
    }

    /** Перечитывает список: после выдачи разрешений или возврата из настроек. */
    fun refresh() {
        refreshTrigger.value += 1
    }

    fun deleteConversation(threadId: Long) {
        viewModelScope.launch {
            event.value =
                if (deleteConversationUseCase(threadId)) {
                    ConversationsEvent.Deleted(threadId)
                } else {
                    ConversationsEvent.DeleteFailed
                }
        }
    }

    fun archiveConversation(threadId: Long) {
        viewModelScope.launch {
            setConversationArchived(threadId, archived = true)
            event.value = ConversationsEvent.Archived
        }
    }

    fun blockConversation(conversation: ConversationSummary) {
        viewModelScope.launch {
            blockConversationUseCase(conversation)
            event.value = ConversationsEvent.Blocked
        }
    }

    fun onEventHandled() {
        event.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
