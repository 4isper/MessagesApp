package com.m4isper.messagesapp.presentation.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.usecase.ObserveConversationsUseCase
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

data class ConversationsUiState(
    val query: String = "",
    val content: Loadable<List<ConversationSummary>> = Loadable.Loading,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ConversationsViewModel(
    private val observeConversations: ObserveConversationsUseCase,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val refreshTrigger = MutableStateFlow(0)

    private val conversations: Flow<Loadable<List<ConversationSummary>>> =
        refreshTrigger.flatMapLatest {
            observeConversations()
                .map<List<ConversationSummary>, Loadable<List<ConversationSummary>>> { Loadable.Content(it) }
                .onStart { emit(Loadable.Loading) }
                .catch { emit(Loadable.Error(it)) }
        }

    val uiState: StateFlow<ConversationsUiState> =
        combine(conversations, query) { content, currentQuery ->
            val filtered =
                when (content) {
                    is Loadable.Content ->
                        Loadable.Content(filterConversations(content.data, currentQuery))
                    else -> content
                }
            ConversationsUiState(query = currentQuery, content = filtered)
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

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
