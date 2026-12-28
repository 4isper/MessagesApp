package com.m4isper.messagesapp.presentation.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.conversations.applyConversationFilter
import com.m4isper.messagesapp.domain.conversations.filterByFolder
import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.conversations.folderThreadIds
import com.m4isper.messagesapp.domain.conversations.folderUnreadCounts
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.conversations.unreadCountsByFilter
import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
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
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveSavedSearchesUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.RemoveSavedSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSearchUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

sealed interface ConversationsEvent {
    data class Deleted(
        val threadId: Long,
    ) : ConversationsEvent

    data object DeleteFailed : ConversationsEvent

    data class Archived(
        val threadIds: Set<Long>,
    ) : ConversationsEvent

    /** Адреса всех участников: отмена блокировки снимает её со всех сразу. */
    data class Blocked(
        val addresses: List<String>,
        val threadId: Long,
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
    /** Пользовательские папки чатов и назначения веток. */
    val chatFolders: ChatFolders = ChatFolders(),
    /** Выбранная папка как дополнительный фильтр; `null` — без папки. */
    val selectedFolderId: String? = null,
    /** Число непрочитанных чатов в каждой папке (нулевые не входят). */
    val folderCounts: Map<String, Int> = emptyMap(),
    /** Диалоги, восстановленные отменой: список должен показать их на экране. */
    val revealThreadIds: Set<Long> = emptySet(),
)

private data class ConversationFilterInput(
    val query: String,
    val filter: ConversationFilter,
    val folders: ChatFolders,
    val folderId: String?,
    val starredThreadIds: Set<Long>,
)

private data class ConversationTransient(
    val event: ConversationsEvent?,
    val window: DeleteWindow?,
    val revealThreadIds: Set<Long>,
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
    observeChatFolders: ObserveChatFoldersUseCase,
    private val setChatFolders: SetChatFoldersUseCase,
    observeStarredMessages: ObserveStarredMessagesUseCase,
) : ViewModel() {
    private val starredThreads: Flow<Set<Long>> =
        observeStarredMessages()
            .map { hits -> hits.map { hit -> hit.threadId }.toSet() }
            .onStart { emit(emptySet()) }
            .catch { emit(emptySet()) }
    private val contacts = MutableStateFlow<List<PhoneContact>>(emptyList())
    private val filter = MutableStateFlow(ConversationFilter.ALL)
    private val chatFolders = MutableStateFlow(ChatFolders())
    private val selectedFolder = MutableStateFlow<String?>(null)
    private val searchHits = MutableStateFlow<List<SearchMessageHit>>(emptyList())
    private var searchJob: Job? = null
    private val query = MutableStateFlow("")
    private val refreshTrigger = MutableStateFlow(0)
    private val event = MutableStateFlow<ConversationsEvent?>(null)
    private val reveal = MutableStateFlow<Set<Long>>(emptySet())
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

    private val loadedOnce = AtomicBoolean(false)

    private val conversations: Flow<Loadable<ConversationList>> =
        refreshTrigger.flatMapLatest {
            observeConversationList()
                // Пока открыт поиск, результаты по сообщениям пересчитываются вслед за
                // провайдером: удалённый или изменённый чат не должен оставлять мёртвые
                // совпадения в секции «Сообщения».
                .onEach { if (query.value.isNotBlank()) scheduleSearch(query.value.trim()) }
                .map<ConversationList, Loadable<ConversationList>> { list ->
                    loadedOnce.set(true)
                    Loadable.Content(list)
                }
                // Skeleton нужен только на первой загрузке; при возврате на экран
                // показываем прошлый список и обновляем его в фоне.
                .onStart { if (!loadedOnce.get()) emit(Loadable.Loading) }
                .catch { emit(Loadable.Error(it)) }
        }

    init {
        viewModelScope.launch {
            observeChatFolders()
                .catch { emit(ChatFolders()) }
                .collect { folders ->
                    chatFolders.value = folders
                    val selected = selectedFolder.value
                    if (selected != null && folders.folders.none { it.id == selected }) selectedFolder.value = null
                }
        }
    }

    private val filterInput: Flow<ConversationFilterInput> =
        combine(
            query,
            filter,
            chatFolders,
            selectedFolder,
            starredThreads,
        ) { text, activeFilter, folders, folderId, starred ->
            ConversationFilterInput(text, activeFilter, folders, folderId, starred)
        }

    private val transient: Flow<ConversationTransient> =
        combine(event, pendingDelete.window, reveal) { pendingEvent, window, revealIds ->
            ConversationTransient(pendingEvent, window, revealIds)
        }

    val uiState: StateFlow<ConversationsUiState> =
        combine(
            conversations,
            filterInput,
            transient,
            observeDrafts(),
        ) { content, input, transientState, drafts ->
            val pendingEvent = transientState.event
            val window = transientState.window
            // Удаляемый диалог скрыт, пока открыто окно отмены: провайдер ещё не тронут.
            val pendingIds = window?.threadIds.orEmpty()
            val loaded = (content as? Loadable.Content)?.data
            val currentFolders = input.folders
            val selectedFolderId =
                input.folderId?.takeIf { id -> currentFolders.folders.any { folder -> folder.id == id } }
            val searched =
                loaded
                    ?.active
                    ?.filterNot { conversation -> conversation.threadId in pendingIds }
                    ?.let { active -> filterConversations(active, input.query, currentFolders, input.starredThreadIds) }
                    .orEmpty()
            val bySmartFilter = applyConversationFilter(searched, input.filter)
            val visible = filterByFolder(bySmartFilter, currentFolders, selectedFolderId)
            val filtered =
                if (loaded == null) {
                    content
                } else {
                    Loadable.Content(
                        loaded.copy(
                            active = visible.withDraftSnippets(drafts),
                            archived =
                                loaded.archived.filterNot { conversation ->
                                    conversation.threadId in pendingIds
                                },
                        ),
                    )
                }
            ConversationsUiState(
                query = input.query,
                content = filtered,
                event = pendingEvent,
                deleteWindow = window,
                filter = input.filter,
                filterCounts = unreadCountsByFilter(searched),
                chatFolders = currentFolders,
                selectedFolderId = selectedFolderId,
                folderCounts = folderUnreadCounts(searched, currentFolders),
                revealThreadIds = transientState.revealThreadIds,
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
            val folderThreads = parseSearchQuery(state.query).folderThreadIds(state.chatFolders)
            // Удаляемый диалог скрыт окном отмены: его совпадения тоже прячем до отмены или коммита.
            val pendingIds = state.deleteWindow?.threadIds.orEmpty()
            state.copy(
                searchHits =
                    hits.filter { hit ->
                        hit.threadId !in lockedIds &&
                            hit.threadId !in pendingIds &&
                            (folderThreads == null || hit.threadId in folderThreads)
                    },
            )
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

    /** Выбирает папку чатов как дополнительный фильтр; `null` — показать все папки. */
    fun setFolderFilter(folderId: String?) {
        val known = chatFolders.value.folders.any { folder -> folder.id == folderId }
        selectedFolder.value = folderId?.takeIf { known }
    }

    /** Назначает чат в папку; `null` снимает назначение. */
    fun assignFolder(
        threadId: Long,
        folderId: String?,
    ) {
        val current = chatFolders.value
        val valid = folderId?.takeIf { id -> current.folders.any { folder -> folder.id == id } }
        val assignments =
            if (valid == null) {
                current.assignments - threadId
            } else {
                current.assignments + (threadId to valid)
            }
        saveFolders(current.copy(assignments = assignments))
    }

    /** Назначает несколько чатов в папку (`null` — снять папку) одним изменением. */
    fun assignFolderToThreads(
        threadIds: Set<Long>,
        folderId: String?,
    ) {
        if (threadIds.isEmpty()) return
        val current = chatFolders.value
        val valid = folderId?.takeIf { id -> current.folders.any { folder -> folder.id == id } }
        val assignments =
            if (valid == null) {
                current.assignments - threadIds
            } else {
                current.assignments + threadIds.associateWith { valid }
            }
        saveFolders(current.copy(assignments = assignments))
    }

    /** Создаёт папку [name] (или берёт одноимённую) и сразу назначает её чату. */
    fun createFolderAndAssign(
        threadId: Long,
        name: String,
    ) {
        val cleaned = name.trim().take(ChatFolders.MAX_NAME_LENGTH)
        if (cleaned.isEmpty()) return
        val current = chatFolders.value
        val existing = current.folders.firstOrNull { folder -> folder.name.equals(cleaned, ignoreCase = true) }
        if (existing == null && current.folders.size >= ChatFolders.MAX_FOLDERS) return
        val folder = existing ?: ChatFolder(id = UUID.randomUUID().toString(), name = cleaned)
        val folders = if (existing == null) current.folders + folder else current.folders
        saveFolders(current.copy(folders = folders, assignments = current.assignments + (threadId to folder.id)))
    }

    /** Удаляет папку и снимает назначения её чатов; выбранный фильтр папки сбрасывается. */
    fun deleteFolder(folderId: String) {
        val current = chatFolders.value
        if (current.folders.none { folder -> folder.id == folderId }) return
        saveFolders(
            current.copy(
                folders = current.folders.filterNot { folder -> folder.id == folderId },
                assignments = current.assignments.filterValues { assigned -> assigned != folderId },
            ),
        )
        if (selectedFolder.value == folderId) selectedFolder.value = null
    }

    private fun saveFolders(next: ChatFolders) {
        chatFolders.value = next
        viewModelScope.launch { setChatFolders(next) }
    }

    fun onQueryChange(value: String) {
        query.value = value
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            searchJob = null
            searchHits.value = emptyList()
            return
        }
        scheduleSearch(trimmed)
    }

    /** Перезапускает полнотекстовый поиск по текущему запросу (с дебаунсом). */
    private fun scheduleSearch(trimmed: String) {
        searchJob?.cancel()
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
        observeConversationList.refresh()
    }

    /** Ставит диалог в очередь удаления: снекбар с «Отменить» открывает окно отмены. */
    fun deleteConversation(threadId: Long) {
        if (pendingDelete.stage(threadId)) event.value = ConversationsEvent.Deleted(threadId)
    }

    /** Отмена обратимого действия из снекбара: удаление, архивация или блокировка. */
    fun undo(event: ConversationsEvent) {
        when (event) {
            is ConversationsEvent.Deleted -> reveal.value = pendingDelete.undo()
            is ConversationsEvent.Archived -> undoArchive(event.threadIds)
            is ConversationsEvent.Blocked -> undoBlock(event.addresses, event.threadId)
            ConversationsEvent.DeleteFailed -> Unit
        }
    }

    /** Список прокрутил восстановленный отменой диалог в зону видимости. */
    fun onRevealHandled() {
        reveal.value = emptySet()
    }

    fun deleteWindowClosed() {
        pendingDelete.windowClosed()
    }

    /** Пакетное удаление из режима выбора: одно окно отмены на все выбранные диалоги. */
    fun deleteConversations(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        val staged = threadIds.filter(pendingDelete::stage)
        if (staged.isNotEmpty()) event.value = ConversationsEvent.Deleted(staged.first())
    }

    /** Пакетная архивация из режима выбора: одно событие и одна отмена на все диалоги. */
    fun archiveConversations(threadIds: Set<Long>) {
        archiveThreads(threadIds)
    }

    /** Пакетно закрепляет или открепляет выбранные диалоги. */
    fun setConversationsPinned(
        threadIds: Set<Long>,
        pinned: Boolean,
    ) {
        viewModelScope.launch {
            threadIds.forEach { id -> setConversationPinned(id, pinned) }
        }
    }

    /** Пакетно включает или выключает беззвучный режим выбранных диалогов. */
    fun setConversationsMuted(
        threadIds: Set<Long>,
        muted: Boolean,
    ) {
        viewModelScope.launch {
            threadIds.forEach { id -> setConversationMuted(id, muted) }
        }
    }

    fun markConversationsRead(threadIds: Set<Long>) {
        viewModelScope.launch {
            threadIds.forEach { id -> markConversationReadUseCase(id) }
        }
    }

    fun archiveConversation(threadId: Long) {
        archiveThreads(setOf(threadId))
    }

    private fun archiveThreads(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        viewModelScope.launch {
            threadIds.forEach { id -> setConversationArchived(id, archived = true) }
            event.value = ConversationsEvent.Archived(threadIds)
        }
    }

    private fun undoArchive(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        viewModelScope.launch {
            threadIds.forEach { id -> setConversationArchived(id, archived = false) }
            reveal.value = threadIds
        }
    }

    fun blockConversation(conversation: ConversationSummary) {
        viewModelScope.launch {
            blockConversationUseCase(conversation)
            val addresses = conversation.participants.map { it.address }.filter { it.isNotBlank() }
            event.value = ConversationsEvent.Blocked(addresses, conversation.threadId)
        }
    }

    private fun undoBlock(
        addresses: List<String>,
        threadId: Long,
    ) {
        viewModelScope.launch {
            addresses.forEach { address -> unblockAddress(address) }
            reveal.value = setOf(threadId)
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
