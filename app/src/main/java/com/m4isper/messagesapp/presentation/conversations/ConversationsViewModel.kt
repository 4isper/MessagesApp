package com.m4isper.messagesapp.presentation.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.conversations.applyConversationFilter
import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.conversations.unreadCountsByFilter
import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.PhoneContact
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.LoadPhoneContactsUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationReadUseCase
import com.m4isper.messagesapp.domain.usecase.MarkConversationUnreadUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSavedSearchesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveSavedSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationCustomizationUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationMutedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationPinnedUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import com.m4isper.messagesapp.domain.usecase.UnblockAddressUseCase
import com.m4isper.messagesapp.presentation.common.DeleteWindow
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.PendingDelete
import com.m4isper.messagesapp.presentation.snooze.ConversationSnoozeController
import com.m4isper.messagesapp.presentation.snooze.SnoozeAlarmScheduler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    data class Archived(
        val threadId: Long,
    ) : ConversationsEvent

    /** Адреса всех участников: отмена блокировки снимает её со всех сразу. */
    data class Blocked(
        val addresses: List<String>,
    ) : ConversationsEvent
}

data class ConversationsUiState(
    val query: String = "",
    val content: Loadable<ConversationList> = Loadable.Loading,
    val event: ConversationsEvent? = null,
    val deleteWindow: DeleteWindow? = null,
    /** Найденные по тексту сообщения во всех ветках (полнотекстовый поиск). */
    val searchHits: List<SearchMessageHit> = emptyList(),
    /** Контакты с номерами для пикера в листе нового сообщения. */
    val contacts: List<PhoneContact> = emptyList(),
    /** Активный быстрый фильтр списка. */
    val filter: ConversationFilter = ConversationFilter.ALL,
    /** Число непрочитанных диалогов по каждому быстрому фильтру (нулевые не входят). */
    val filterCounts: Map<ConversationFilter, Int> = emptyMap(),
    /** Сохранённые поисковые запросы с операторами. */
    val savedSearches: List<String> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // Осознанно: у списка диалогов своя функция на каждое действие строки.
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ConversationsViewModel(
    private val observeConversationList: ObserveConversationListUseCase,
    deleteConversationUseCase: DeleteConversationUseCase,
    private val setConversationArchived: SetConversationArchivedUseCase,
    private val blockConversationUseCase: BlockConversationUseCase,
    private val unblockAddress: UnblockAddressUseCase,
    private val markConversationReadUseCase: MarkConversationReadUseCase,
    private val markConversationUnreadUseCase: MarkConversationUnreadUseCase,
    private val setConversationPinned: SetConversationPinnedUseCase,
    private val setConversationMuted: SetConversationMutedUseCase,
    setConversationSnoozedUntil: SetConversationSnoozedUntilUseCase,
    clearConversationSnooze: ClearConversationSnoozeUseCase,
    snoozeAlarmScheduler: SnoozeAlarmScheduler,
    private val setConversationCustomization: SetConversationCustomizationUseCase,
    private val searchMessages: SearchMessagesUseCase,
    observeDrafts: ObserveDraftsUseCase,
    private val loadPhoneContacts: LoadPhoneContactsUseCase,
    observeSavedSearches: ObserveSavedSearchesUseCase,
    private val saveSearch: SaveSearchUseCase,
    private val removeSavedSearch: RemoveSavedSearchUseCase,
) : ViewModel() {
    private val contacts = MutableStateFlow<List<PhoneContact>>(emptyList())
    private val filter = MutableStateFlow(ConversationFilter.ALL)
    private val searchHits = MutableStateFlow<List<SearchMessageHit>>(emptyList())
    private var searchJob: Job? = null
    private val query = MutableStateFlow("")
    private val refreshTrigger = MutableStateFlow(0)
    private val event = MutableStateFlow<ConversationsEvent?>(null)
    private val snoozeController =
        ConversationSnoozeController(
            viewModelScope,
            setConversationSnoozedUntil,
            clearConversationSnooze,
            snoozeAlarmScheduler,
        )
    private val pendingDelete =
        PendingDelete(
            scope = viewModelScope,
            deleteConversation = { threadId -> deleteConversationUseCase(threadId) },
            onFailure = { event.value = ConversationsEvent.DeleteFailed },
        )

    private val conversations: Flow<Loadable<ConversationList>> =
        refreshTrigger.flatMapLatest {
            observeConversationList()
                .map<ConversationList, Loadable<ConversationList>> { Loadable.Content(it) }
                .onStart { emit(Loadable.Loading) }
                .catch { emit(Loadable.Error(it)) }
        }

    val uiState: StateFlow<ConversationsUiState> =
        combine(
            conversations,
            combine(query, filter) { text, activeFilter -> text to activeFilter },
            event,
            pendingDelete.window,
            observeDrafts(),
        ) { content, queryAndFilter, pendingEvent, window, drafts ->
            val (currentQuery, currentFilter) = queryAndFilter
            // Удаляемый диалог скрыт, пока открыто окно отмены: провайдер ещё не тронут.
            val pendingIds = window?.threadIds.orEmpty()
            val loaded = (content as? Loadable.Content)?.data
            val searched =
                loaded
                    ?.active
                    ?.filterNot { conversation -> conversation.threadId in pendingIds }
                    ?.let { active -> filterConversations(active, currentQuery) }
                    .orEmpty()
            val filtered =
                if (loaded == null) {
                    content
                } else {
                    Loadable.Content(
                        loaded.copy(
                            active = applyConversationFilter(searched, currentFilter).withDraftSnippets(drafts),
                            archived =
                                loaded.archived.filterNot { conversation ->
                                    conversation.threadId in pendingIds
                                },
                        ),
                    )
                }
            ConversationsUiState(
                query = currentQuery,
                content = filtered,
                event = pendingEvent,
                deleteWindow = window,
                filter = currentFilter,
                filterCounts = unreadCountsByFilter(searched),
            )
        }.combine(searchHits) { state, hits ->
            // Совпадения из закрытых чатов не должны всплывать в поиске по списку.
            val lockedIds =
                (state.content as? Loadable.Content)
                    ?.data
                    ?.locked
                    .orEmpty()
                    .map { it.threadId }
                    .toSet()
            state.copy(searchHits = hits.filterNot { hit -> hit.threadId in lockedIds })
        }.combine(contacts) { state, list -> state.copy(contacts = list) }
            .combine(observeSavedSearches()) { state, saved -> state.copy(savedSearches = saved) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ConversationsUiState(),
            )

    /** Загружает контакты для пикера получателей; без доступа к ним список остаётся пустым. */
    fun loadContacts() {
        viewModelScope.launch {
            contacts.value = runCatching { loadPhoneContacts() }.getOrDefault(emptyList())
        }
    }

    /** Переключает быстрый фильтр списка диалогов. */
    fun setFilter(value: ConversationFilter) {
        filter.value = value
    }

    fun onQueryChange(value: String) {
        query.value = value
        searchJob?.cancel()
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            searchHits.value = emptyList()
            return
        }
        searchJob =
            viewModelScope.launch {
                delay(SEARCH_DEBOUNCE_MS)
                val hits = runCatching { searchMessages(trimmed) }.getOrDefault(emptyList())
                if (query.value.trim() == trimmed) searchHits.value = hits
            }
    }

    fun togglePinned(
        threadId: Long,
        pinned: Boolean,
    ) {
        viewModelScope.launch { setConversationPinned(threadId, pinned) }
    }

    fun toggleMuted(
        threadId: Long,
        muted: Boolean,
    ) {
        viewModelScope.launch { setConversationMuted(threadId, muted) }
    }

    /** Откладывает диалог до [untilMillis]: он уйдёт из списка и вернётся сам. */
    fun snoozeConversation(
        threadId: Long,
        untilMillis: Long,
    ) = snoozeController.snooze(threadId, untilMillis)

    /** Сохраняет текущий поисковый запрос в список фильтров. */
    fun saveSearchQuery(query: String) {
        viewModelScope.launch { saveSearch(query) }
    }

    /** Удаляет сохранённый поисковый фильтр. */
    fun removeSavedSearchQuery(query: String) {
        viewModelScope.launch { removeSavedSearch(query) }
    }

    /** Сохраняет локальное имя, заметку и цвет аватара диалога. */
    fun setCustomization(
        threadId: Long,
        title: String,
        note: String,
        colorIndex: Int?,
    ) {
        viewModelScope.launch {
            setConversationCustomization(threadId, ConversationCustomization(title, note, colorIndex))
        }
    }

    fun markConversationUnread(threadId: Long) {
        viewModelScope.launch { markConversationUnreadUseCase(threadId) }
    }

    /** Перечитывает список: после выдачи разрешений или возврата из настроек. */
    fun refresh() {
        refreshTrigger.value += 1
    }

    /** Ставит диалог в очередь удаления: снекбар с «Отменить» открывает окно отмены. */
    fun deleteConversation(threadId: Long) {
        pendingDelete.stage(threadId)
        event.value = ConversationsEvent.Deleted(threadId)
    }

    /** Отмена обратимого действия из снекбара: удаление, архивация или блокировка. */
    fun undo(event: ConversationsEvent) {
        when (event) {
            is ConversationsEvent.Deleted -> pendingDelete.undo()
            is ConversationsEvent.Archived -> undoArchive(event.threadId)
            is ConversationsEvent.Blocked -> undoBlock(event.addresses)
            ConversationsEvent.DeleteFailed -> Unit
        }
    }

    fun deleteWindowClosed() {
        pendingDelete.windowClosed()
    }

    /** Пакетное удаление из режима выбора: одно окно отмены на все выбранные диалоги. */
    fun deleteConversations(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        threadIds.forEach(pendingDelete::stage)
        event.value = ConversationsEvent.Deleted(threadIds.first())
    }

    fun archiveConversations(threadIds: Set<Long>) {
        viewModelScope.launch {
            threadIds.forEach { id -> setConversationArchived(id, archived = true) }
        }
    }

    fun markConversationsRead(threadIds: Set<Long>) {
        viewModelScope.launch {
            threadIds.forEach { id -> markConversationReadUseCase(id) }
        }
    }

    fun archiveConversation(threadId: Long) {
        viewModelScope.launch {
            setConversationArchived(threadId, archived = true)
            event.value = ConversationsEvent.Archived(threadId)
        }
    }

    private fun undoArchive(threadId: Long) {
        viewModelScope.launch {
            setConversationArchived(threadId, archived = false)
        }
    }

    fun blockConversation(conversation: ConversationSummary) {
        viewModelScope.launch {
            blockConversationUseCase(conversation)
            val addresses = conversation.participants.map { it.address }.filter { it.isNotBlank() }
            event.value = ConversationsEvent.Blocked(addresses)
        }
    }

    private fun undoBlock(addresses: List<String>) {
        viewModelScope.launch {
            addresses.forEach { address -> unblockAddress(address) }
        }
    }

    /** Свайп «Прочитано»: снимает счётчик непрочитанных, уведомление гасит экран. */
    fun markConversationRead(threadId: Long) {
        viewModelScope.launch { markConversationReadUseCase(threadId) }
    }

    fun onEventHandled() {
        event.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}
