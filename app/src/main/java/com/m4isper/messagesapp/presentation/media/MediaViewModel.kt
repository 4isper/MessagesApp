package com.m4isper.messagesapp.presentation.media

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.model.MediaItem
import com.m4isper.messagesapp.domain.usecase.LoadMediaUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Состояние витрины «Медиа и файлы»: вложения всех чатов, фильтр типа, период и поиск. */
data class MediaUiState(
    val loading: Boolean = true,
    val items: List<MediaEntry> = emptyList(),
    val filter: MediaFilter = MediaFilter.ALL,
    val period: MediaPeriod = MediaPeriod.ALL,
    val query: String = "",
)

/** Вложения MMS всех чатов с названиями переписок; фильтр применяется на экране. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class MediaViewModel(
    private val loadMedia: LoadMediaUseCase,
    observeConversations: ObserveConversationListUseCase,
) : ViewModel() {
    private val loaded = MutableStateFlow<List<MediaItem>?>(null)
    private val filter = MutableStateFlow(MediaFilter.ALL)
    private val period = MutableStateFlow(MediaPeriod.ALL)
    private val query = MutableStateFlow("")

    init {
        refresh()
    }

    val uiState: StateFlow<MediaUiState> =
        combine(
            loaded,
            observeConversations(),
            filter,
            period,
            query,
        ) { items, conversations, activeFilter, activePeriod, activeQuery ->
            if (items == null) {
                MediaUiState(loading = true, filter = activeFilter, period = activePeriod, query = activeQuery)
            } else {
                val titles =
                    (
                        conversations.active +
                            conversations.archived +
                            conversations.blocked +
                            conversations.spam +
                            conversations.locked +
                            conversations.snoozed
                    ).associate { conversation -> conversation.threadId to conversation.title }
                MediaUiState(
                    loading = false,
                    items = items.map { item -> MediaEntry(item = item, chatTitle = titles[item.threadId].orEmpty()) },
                    filter = activeFilter,
                    period = activePeriod,
                    query = activeQuery,
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = MediaUiState(),
        )

    /** Перечитывает вложения из провайдера: экран вызывает при возврате на него. */
    fun refresh() {
        viewModelScope.launch {
            loaded.value = runCatching { loadMedia() }.getOrDefault(emptyList())
        }
    }

    fun setFilter(value: MediaFilter) {
        filter.value = value
    }

    fun setPeriod(value: MediaPeriod) {
        period.value = value
    }

    fun setQuery(value: String) {
        query.value = value
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
