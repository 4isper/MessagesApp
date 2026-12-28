package com.m4isper.messagesapp.presentation.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m4isper.messagesapp.domain.conversations.filterByFolder
import com.m4isper.messagesapp.domain.conversations.filterConversations
import com.m4isper.messagesapp.domain.conversations.folderThreadIds
import com.m4isper.messagesapp.domain.conversations.folderUnreadCounts
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.conversations.withDraftSnippets
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationList
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.usecase.DeleteConversationUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveConversationListUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveDraftsUseCase
import com.m4isper.messagesapp.domain.usecase.ObserveStarredMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SearchMessagesUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatFoldersUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationArchivedUseCase
import com.m4isper.messagesapp.presentation.common.DeleteWindow
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.PendingDelete
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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
    val chatFolders: ChatFolders = ChatFolders(),
    val selectedFolderId: String? = null,
    val folderCounts: Map<String, Int> = emptyMap(),
    val query: String = "",
    val searchHits: List<SearchMessageHit> = emptyList(),
    /** Диалоги, восстановленные отменой удаления: список должен показать их на экране. */
    val revealThreadIds: Set<Long> = emptySet(),
)

private data class ArchiveTransient(
    val event: ArchiveEvent?,
    val window: DeleteWindow?,
    val revealThreadIds: Set<Long>,
)

private data class ArchiveFolderInput(
    val folders: ChatFolders,
    val folderId: String?,
    val starredThreadIds: Set<Long>,
)

private data class ArchiveFilterInput(
    val folders: ChatFolders,
    val folderId: String?,
    val starredThreadIds: Set<Long>,
    val query: String,
    val hits: List<SearchMessageHit>,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
@Suppress("TooManyFunctions") // Осознанно: поиск, фильтр папки и пакетные действия архива в одном ViewModel.
class ArchiveViewModel(
    observeConversationList: ObserveConversationListUseCase,
    private val setConversationArchived: SetConversationArchivedUseCase,
    private val deleteConversationUseCase: DeleteConversationUseCase,
    observeDrafts: ObserveDraftsUseCase,
    observeChatFolders: ObserveChatFoldersUseCase,
    observeStarredMessages: ObserveStarredMessagesUseCase,
    private val searchMessages: SearchMessagesUseCase,
    private val setChatFolders: SetChatFoldersUseCase,
) : ViewModel() {
    private val event = MutableStateFlow<ArchiveEvent?>(null)
    private val selectedFolder = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")
    private val reveal = MutableStateFlow<Set<Long>>(emptySet())
    private val searchHits = MutableStateFlow<List<SearchMessageHit>>(emptyList())
    private var searchJob: Job? = null
    private val pendingDelete =
        PendingDelete(
            scope = viewModelScope,
            deleteConversation = { threadId -> deleteConversationUseCase(threadId) },
            onFailure = { event.value = ArchiveEvent.DeleteFailed },
        )

    private val archived: Flow<Loadable<List<ConversationSummary>>> =
        observeConversationList()
            // Результаты поиска по архиву пересчитываются вслед за провайдером, чтобы
            // удалённые или изменённые чаты не оставляли устаревших совпадений.
            .onEach { if (query.value.isNotBlank()) scheduleSearch(query.value.trim()) }
            .map<ConversationList, Loadable<List<ConversationSummary>>> { Loadable.Content(it.archived) }
            .onStart { emit(Loadable.Loading) }
            .catch { emit(Loadable.Error(it)) }

    private val starredThreads: Flow<Set<Long>> =
        observeStarredMessages()
            .map { hits -> hits.map { hit -> hit.threadId }.toSet() }
            .onStart { emit(emptySet()) }
            .catch { emit(emptySet()) }

    private val folderInput: Flow<ArchiveFolderInput> =
        combine(
            observeChatFolders().catch { emit(ChatFolders()) },
            selectedFolder,
            starredThreads,
        ) { folders, folderId, starred ->
            ArchiveFolderInput(folders, folderId, starred)
        }

    private val filterInput: Flow<ArchiveFilterInput> =
        combine(folderInput, query, searchHits) { folder, raw, hits ->
            ArchiveFilterInput(folder.folders, folder.folderId, folder.starredThreadIds, raw, hits)
        }

    private val transient: Flow<ArchiveTransient> =
        combine(event, pendingDelete.window, reveal) { pendingEvent, window, revealIds ->
            ArchiveTransient(pendingEvent, window, revealIds)
        }

    val uiState: StateFlow<ArchiveUiState> =
        combine(
            archived,
            transient,
            observeDrafts(),
            filterInput,
        ) { content, transientState, drafts, input ->
            val pendingEvent = transientState.event
            val window = transientState.window
            val pendingIds = window?.threadIds.orEmpty()
            val selectedFolderId =
                input.folderId?.takeIf { id -> input.folders.folders.any { folder -> folder.id == id } }
            var folderCounts: Map<String, Int> = emptyMap()
            val visibleContent: Loadable<List<ConversationSummary>>
            val visibleHits: List<SearchMessageHit>
            if (content is Loadable.Content) {
                val base = content.data.filterNot { it.threadId in pendingIds }
                folderCounts = folderUnreadCounts(base, input.folders)
                val scoped = filterByFolder(base, input.folders, selectedFolderId)
                visibleHits = archivedSearchHits(scoped, input)
                val filtered = filterConversations(scoped, input.query, input.folders, input.starredThreadIds)
                visibleContent = Loadable.Content(filtered.withDraftSnippets(drafts))
            } else {
                visibleContent = content
                visibleHits = emptyList()
            }
            ArchiveUiState(
                content = visibleContent,
                event = pendingEvent,
                deleteWindow = window,
                chatFolders = input.folders,
                selectedFolderId = selectedFolderId,
                folderCounts = folderCounts,
                query = input.query,
                searchHits = visibleHits,
                revealThreadIds = transientState.revealThreadIds,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ArchiveUiState(),
        )

    /** Выбирает папку как дополнительный фильтр архива; `null` — показать весь архив. */
    fun setFolderFilter(folderId: String?) {
        val known =
            uiState.value.chatFolders.folders
                .any { folder -> folder.id == folderId }
        selectedFolder.value = folderId?.takeIf { known }
    }

    /** Строка поиска по архиву: фильтр диалогов и полнотекстовый поиск по их сообщениям. */
    fun setQuery(value: String) {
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

    /** Перезапускает поиск по архиву для текущего запроса (с дебаунсом). */
    private fun scheduleSearch(trimmed: String) {
        searchJob?.cancel()
        searchJob =
            viewModelScope.launch {
                delay(SEARCH_DEBOUNCE_MS)
                val found = runCatching { searchMessages(trimmed) }.getOrDefault(emptyList())
                if (query.value.trim() == trimmed) searchHits.value = found
            }
    }

    /** Сбрасывает поиск и фильтр папки — пустое состояние архива возвращает весь список. */
    fun clearFilters() {
        query.value = ""
        searchJob?.cancel()
        searchHits.value = emptyList()
        selectedFolder.value = null
    }

    fun unarchive(threadId: Long) {
        viewModelScope.launch {
            setConversationArchived(threadId, archived = false)
        }
    }

    /** Пакетно возвращает выбранные чаты из архива. */
    fun unarchiveConversations(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        viewModelScope.launch {
            threadIds.forEach { threadId -> setConversationArchived(threadId, archived = false) }
        }
    }

    /** Пакетно назначает архивные чаты в папку; `null` снимает папку. */
    fun assignFolderToThreads(
        threadIds: Set<Long>,
        folderId: String?,
    ) {
        if (threadIds.isEmpty()) return
        val current = uiState.value.chatFolders
        val valid = folderId?.takeIf { id -> current.folders.any { folder -> folder.id == id } }
        val assignments =
            if (valid == null) {
                current.assignments - threadIds
            } else {
                current.assignments + threadIds.associateWith { valid }
            }
        viewModelScope.launch {
            setChatFolders(current.copy(assignments = assignments))
        }
    }

    /** Пакетное удаление из архива: одно окно отмены на все выбранные чаты. */
    fun deleteConversations(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        val staged = threadIds.filter(pendingDelete::stage)
        if (staged.isNotEmpty()) event.value = ArchiveEvent.Deleted(staged.first())
    }

    /** Скрывает диалог сразу и запускает окно отмены: провайдер чистится по таймеру. */
    fun deleteConversation(threadId: Long) {
        if (pendingDelete.stage(threadId)) event.value = ArchiveEvent.Deleted(threadId)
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

    private fun archivedSearchHits(
        scoped: List<ConversationSummary>,
        input: ArchiveFilterInput,
    ): List<SearchMessageHit> {
        if (input.query.isBlank()) return emptyList()
        val folderThreads = parseSearchQuery(input.query).folderThreadIds(input.folders)
        val allowed = scoped.map { conversation -> conversation.threadId }.toSet()
        return input.hits.filter { hit ->
            hit.threadId in allowed && (folderThreads == null || hit.threadId in folderThreads)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}
