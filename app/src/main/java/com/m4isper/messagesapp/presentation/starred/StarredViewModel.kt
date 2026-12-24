package com.m4isper.messagesapp.presentation.starred

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.ObserveConversationFlagsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessageStarredUseCase
import com.m4isper.messagesapp.presentation.common.Loadable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StarredUiState(
    val content: Loadable<List<SearchMessageHit>> = Loadable.Loading,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class StarredViewModel(
    observeStarredMessages: ObserveStarredMessagesUseCase,
    observeConversationFlags: ObserveConversationFlagsUseCase,
    private val setMessageStarred: SetMessageStarredUseCase,
) : ViewModel() {
    val uiState: StateFlow<StarredUiState> =
        combine(
            observeStarredMessages(),
            observeConversationFlags().catch { emit(ConversationFlags()) },
        ) { hits, flags ->
            // Сообщения из закрытых замком чатов не показываем в общем избранном.
            hits.filterNot { hit -> flags.isLocked(hit.threadId) }
        }.map<List<SearchMessageHit>, Loadable<List<SearchMessageHit>>> { hits ->
            if (hits.isEmpty()) Loadable.Empty else Loadable.Content(hits)
        }.onStart { emit(Loadable.Loading) }
            .catch { emit(Loadable.Error(it)) }
            .map(::StarredUiState)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = StarredUiState(),
            )

    /** Снимает звёздочку: сообщение сразу исчезает из избранного, оставаясь в переписке. */
    fun unstar(messageKey: String) {
        viewModelScope.launch { setMessageStarred(messageKey, false) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
