package com.m4isper.messagesapp.presentation.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.presentation.common.DeleteWindow
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.PendingDelete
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
import kotlinx.coroutines.launch

sealed interface ArchiveEvent {
    data class Deleted(
        val threadId: Long,
    ) : ArchiveEvent

    data object DeleteFailed : ArchiveEvent
}

data class ArchiveUiState(
    val content: Loadable<List<ConversationSummary>> = Loadable.Loading,
    val event: ArchiveEvent? = null,
    val deleteWindow: DeleteWindow? = null,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ArchiveViewModel(
    observeConversationList: ObserveConversationListUseCase,
    private val setConversationArchived: SetConversationArchivedUseCase,
    deleteConversationUseCase: DeleteConversationUseCase,
    observeDrafts: ObserveDraftsUseCase,
) : ViewModel() {
    private val event = MutableStateFlow<ArchiveEvent?>(null)
    private val pendingDelete =
        PendingDelete(
            scope = viewModelScope,
            deleteConversation = { threadId -> deleteConversationUseCase(threadId) },
            onFailure = { event.value = ArchiveEvent.DeleteFailed },
        )

    private val archived: Flow<Loadable<List<ConversationSummary>>> =
        observeConversationList()
            .map<ConversationList, Loadable<List<ConversationSummary>>> { Loadable.Content(it.archived) }
            .onStart { emit(Loadable.Loading) }
            .catch { emit(Loadable.Error(it)) }

    val uiState: StateFlow<ArchiveUiState> =
        combine(archived, event, pendingDelete.window, observeDrafts()) { content, pendingEvent, window, drafts ->
            val pendingIds = window?.threadIds.orEmpty()
            val visible =
                if (content is Loadable.Content) {
                    Loadable.Content(
                        content.data.filterNot { it.threadId in pendingIds }.withDraftSnippets(drafts),
                    )
                } else {
                    content
                }
            ArchiveUiState(content = visible, event = pendingEvent, deleteWindow = window)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ArchiveUiState(),
        )

    fun unarchive(threadId: Long) {
        viewModelScope.launch {
            setConversationArchived(threadId, archived = false)
        }
    }

    /** Скрывает диалог сразу и запускает окно отмены: провайдер чистится по таймеру. */
    fun deleteConversation(threadId: Long) {
        pendingDelete.stage(threadId)
        event.value = ArchiveEvent.Deleted(threadId)
    }

    fun undoDelete() {
        pendingDelete.undo()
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
