package com.m4isper.messagesapp.presentation.conversations

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.permissions.hasCoreSmsPermissions
import com.m4isper.messagesapp.presentation.common.permissions.openAppSettings
import com.m4isper.messagesapp.presentation.common.permissions.smsPermissionsToRequest
import com.m4isper.messagesapp.presentation.common.sms.defaultSmsRoleIntent
import com.m4isper.messagesapp.presentation.common.sms.isDefaultSmsApp
import com.m4isper.messagesapp.presentation.conversations.components.ChatFolderAssignDialog
import com.m4isper.messagesapp.presentation.conversations.components.ConversationFilterRow
import com.m4isper.messagesapp.presentation.conversations.components.ConversationList
import com.m4isper.messagesapp.presentation.conversations.components.ConversationSearchResults
import com.m4isper.messagesapp.presentation.conversations.components.ConversationsSelectionTopBar
import com.m4isper.messagesapp.presentation.conversations.components.ConversationsTopBar
import com.m4isper.messagesapp.presentation.conversations.components.DefaultSmsBanner
import com.m4isper.messagesapp.presentation.conversations.components.HeaderCollapseState
import com.m4isper.messagesapp.presentation.conversations.components.NewMessageDialog
import com.m4isper.messagesapp.presentation.conversations.components.SearchSavedFiltersRow
import com.m4isper.messagesapp.presentation.conversations.components.rememberHeaderCollapseConnection
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.snooze.ConversationSnoozeSheet
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.ListSkeleton
import com.m4isper.messagesapp.ui.components.ScreenKeyShortcuts
import com.m4isper.messagesapp.ui.components.performHapticFeedback
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@Composable
fun ConversationsScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    onOpenSearchHit: (SearchMessageHit, ConversationSummary?) -> Unit = { _, _ -> },
    onNewChat: (addresses: List<String>, prefill: String?) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLocked: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSnoozed: () -> Unit = {},
    onOpenMedia: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    modifier: Modifier = Modifier,
    newMessageRequest: Long? = null,
    newMessagePrefill: String? = null,
    onNewMessageRequestHandled: () -> Unit = {},
    viewModel: ConversationsViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var hasPermissions by remember { mutableStateOf(hasCoreSmsPermissions(context)) }
    var isDefaultSms by remember { mutableStateOf(isDefaultSmsApp(context)) }
    var showNewMessageDialog by remember { mutableStateOf(false) }
    var pendingNewMessagePrefill by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<ConversationSummary?>(null) }
    var pendingBlock by remember { mutableStateOf<ConversationSummary?>(null) }
    var snoozeTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var customizeTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var pendingFolderIds by remember { mutableStateOf<Set<Long>?>(null) }
    var searchMode by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snoozedMessage = stringResource(R.string.conversation_snoozed)

    // Ярлык «Новое сообщение» или «Поделиться текстом»: открываем лист и сразу считаем запрос обработанным.
    LaunchedEffect(newMessageRequest) {
        if (newMessageRequest != null) {
            pendingNewMessagePrefill = newMessagePrefill
            showNewMessageDialog = true
            onNewMessageRequestHandled()
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) {
            val granted = hasCoreSmsPermissions(context)
            hasPermissions = granted
            if (granted) viewModel.refresh()
        }
    val roleLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) {
            isDefaultSms = isDefaultSmsApp(context)
            viewModel.refresh()
        }

    // Возврат из настроек или системного диалога роли: перечитываем только при изменениях.
    LifecycleResumeEffect(context) {
        val granted = hasCoreSmsPermissions(context)
        val defaultSms = isDefaultSmsApp(context)
        val permissionsChanged = granted != hasPermissions
        val roleChanged = defaultSms != isDefaultSms
        hasPermissions = granted
        isDefaultSms = defaultSms
        if (granted && (permissionsChanged || roleChanged)) viewModel.refresh()
        onPauseOrDispose { /* no-op */ }
    }

    ConversationsEventEffect(
        event = uiState.event,
        snackbarHostState = snackbarHostState,
        onEventHandled = viewModel::onEventHandled,
        onUndo = viewModel::undo,
    )
    // Таймер окна удаления истёк: снекбар с «Отменить» пора закрыть.
    LaunchedEffect(uiState.deleteWindow?.closing) {
        if (uiState.deleteWindow?.closing == true) {
            snackbarHostState.currentSnackbarData?.dismiss()
            viewModel.deleteWindowClosed()
        }
    }

    val closeSearch = {
        searchMode = false
        viewModel.onQueryChange("")
    }
    // Назад из поиска закрывает поиск, а не экран — как в «Контактах».
    BackHandler(enabled = searchMode) { closeSearch() }

    if (!hasPermissions) {
        PermissionGate(
            modifier = modifier,
            onAllow = { permissionLauncher.launch(smsPermissionsToRequest()) },
            onOpenSettings = { context.openAppSettings() },
        )
        return
    }

    ConversationsScaffold(
        uiState = uiState,
        isDefaultSms = isDefaultSms,
        snackbarHostState = snackbarHostState,
        searchMode = searchMode,
        onSearchOpen = { searchMode = true },
        onSearchClose = closeSearch,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::refresh,
        onOpenChat = onOpenChat,
        onOpenSearchHit = onOpenSearchHit,
        searchHits = uiState.searchHits,
        onNewMessageClick = {
            pendingNewMessagePrefill = null
            showNewMessageDialog = true
        },
        onSetDefault = { defaultSmsRoleIntent(context)?.let(roleLauncher::launch) },
        onDeleteRequest = { pendingDelete = it },
        onSwipeDeleteRequest = { conversation -> viewModel.deleteConversation(conversation.threadId) },
        onArchiveRequest = { conversation -> viewModel.archiveConversation(conversation.threadId) },
        onBlockRequest = { pendingBlock = it },
        onMarkReadRequest = { conversation ->
            IncomingSmsNotifier.cancel(context, conversation.threadId)
            viewModel.markConversationRead(conversation.threadId)
        },
        onMarkUnreadRequest = { conversation ->
            IncomingSmsNotifier.cancel(context, conversation.threadId)
            viewModel.markConversationUnread(conversation.threadId)
        },
        onTogglePinRequest = { conversation -> viewModel.togglePinned(conversation.threadId, !conversation.pinned) },
        onToggleMuteRequest = { conversation -> viewModel.toggleMuted(conversation.threadId, !conversation.muted) },
        onSnoozeRequest = { conversation -> snoozeTarget = conversation },
        onCustomizeRequest = { conversation -> customizeTarget = conversation },
        onSaveSearch = viewModel::saveSearchQuery,
        onRemoveSearch = viewModel::removeSavedSearchQuery,
        onArchiveSelected = viewModel::archiveConversations,
        onDeleteSelected = viewModel::deleteConversations,
        onMarkReadSelected = { ids -> markReadAndCancelNotifications(context, viewModel, ids) },
        onMarkAllRead = { ids -> markReadAndCancelNotifications(context, viewModel, ids) },
        onAssignFolderSelected = { ids -> pendingFolderIds = ids },
        onPinSelected = viewModel::setConversationsPinned,
        onMuteSelected = viewModel::setConversationsMuted,
        onClearFolderSelected = { ids -> viewModel.assignFolderToThreads(ids, folderId = null) },
        onOpenArchive = onOpenArchive,
        onOpenLocked = onOpenLocked,
        onOpenBlocked = onOpenBlocked,
        onOpenStarred = onOpenStarred,
        onOpenSettings = onOpenSettings,
        onOpenSnoozed = onOpenSnoozed,
        onOpenMedia = onOpenMedia,
        onOpenTrash = onOpenTrash,
        onFilterChange = viewModel::setFilter,
        onFolderFilterChange = viewModel::setFolderFilter,
        modifier = modifier,
    )

    if (showNewMessageDialog) {
        NewMessageDialog(
            prefill = pendingNewMessagePrefill,
            contacts = uiState.contacts,
            onLoadContacts = viewModel::loadContacts,
            onDismiss = {
                showNewMessageDialog = false
                pendingNewMessagePrefill = null
            },
            onStart = { addresses ->
                val prefill = pendingNewMessagePrefill
                showNewMessageDialog = false
                pendingNewMessagePrefill = null
                onNewChat(addresses, prefill)
            },
        )
    }

    pendingDelete?.let { conversation ->
        ConfirmDialog(
            title = stringResource(R.string.conversations_delete_title),
            text =
                stringResource(
                    R.string.conversations_delete_text,
                    conversation.title.ifBlank { stringResource(R.string.conversation_unknown) }.displayLabel(),
                ),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingDelete = null
                viewModel.deleteConversation(conversation.threadId)
            },
            onDismiss = { pendingDelete = null },
            danger = true,
        )
    }

    pendingFolderIds?.let { ids ->
        ChatFolderAssignDialog(
            folders = uiState.chatFolders.folders,
            onPick = { folderId ->
                pendingFolderIds = null
                viewModel.assignFolderToThreads(ids, folderId)
            },
            onDismiss = { pendingFolderIds = null },
        )
    }

    ConversationCustomizationHost(
        target = customizeTarget,
        folders = uiState.chatFolders,
        onDismiss = { customizeTarget = null },
        onSave = { conversation, customization ->
            customizeTarget = null
            viewModel.setCustomization(
                threadId = conversation.threadId,
                title = customization.title,
                note = customization.note,
                colorIndex = customization.colorIndex,
            )
        },
        onFolderSelected = { conversation, folderId -> viewModel.assignFolder(conversation.threadId, folderId) },
        onCreateFolder = { conversation, name -> viewModel.createFolderAndAssign(conversation.threadId, name) },
        onDeleteFolder = viewModel::deleteFolder,
    )

    ConversationSnoozeDialog(
        target = snoozeTarget,
        onDismiss = { snoozeTarget = null },
        onSnooze = { conversation, until ->
            viewModel.snoozeConversation(conversation.threadId, until)
            IncomingSmsNotifier.cancel(context, conversation.threadId)
            snoozeTarget = null
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = snoozedMessage,
                    duration = SnackbarDuration.Short,
                )
            }
        },
    )

    pendingBlock?.let { conversation ->
        ConfirmDialog(
            title = stringResource(R.string.conversations_block_title),
            text =
                stringResource(
                    R.string.conversations_block_text,
                    conversation.title.ifBlank { stringResource(R.string.conversation_unknown) }.displayLabel(),
                ),
            confirmLabel = stringResource(R.string.conversations_block_confirm),
            onConfirm = {
                pendingBlock = null
                viewModel.blockConversation(conversation)
            },
            onDismiss = { pendingBlock = null },
            danger = true,
        )
    }
}

@Composable
private fun ConversationCustomizationHost(
    target: ConversationSummary?,
    folders: ChatFolders,
    onDismiss: () -> Unit,
    onSave: (ConversationSummary, ConversationCustomization) -> Unit,
    onFolderSelected: (ConversationSummary, String?) -> Unit,
    onCreateFolder: (ConversationSummary, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
) {
    val conversation = target ?: return
    ConversationCustomizationDialog(
        titlePlaceholder = conversation.participants.joinToString(separator = ", ") { it.label },
        current =
            ConversationCustomization(
                title = conversation.customTitle,
                note = conversation.customNote,
                colorIndex = conversation.customColor,
            ),
        folders = folders.folders,
        selectedFolderId = folders.assignments[conversation.threadId],
        onFolderSelected = { folderId -> onFolderSelected(conversation, folderId) },
        onCreateFolder = { name -> onCreateFolder(conversation, name) },
        onDeleteFolder = onDeleteFolder,
        onSave = { customization -> onSave(conversation, customization) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun ConversationSnoozeDialog(
    target: ConversationSummary?,
    onDismiss: () -> Unit,
    onSnooze: (ConversationSummary, Long) -> Unit,
) {
    val conversation = target ?: return
    ConversationSnoozeSheet(
        onSnooze = { until -> onSnooze(conversation, until) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun ConversationsEventEffect(
    event: ConversationsEvent?,
    snackbarHostState: SnackbarHostState,
    onEventHandled: () -> Unit,
    onUndo: (ConversationsEvent) -> Unit,
) {
    val context = LocalContext.current
    val deletedText = stringResource(R.string.conversations_deleted)
    val deleteFailedText = stringResource(R.string.conversations_delete_failed)
    val archivedText = stringResource(R.string.conversations_archived)
    val blockedText = stringResource(R.string.conversations_blocked)
    val undoText = stringResource(R.string.action_undo)
    val currentEvent by rememberUpdatedState(event)
    val currentOnEventHandled by rememberUpdatedState(onEventHandled)
    val currentOnUndo by rememberUpdatedState(onUndo)
    // Событие — одноразовый сигнал: эффект не перезапускается на сброс event в null,
    // иначе показ снекбара отменялся бы вместе с корутиной эффекта.
    LaunchedEffect(Unit) {
        snapshotFlow { currentEvent }
            .filterNotNull()
            .collect { pending ->
                val message =
                    when (pending) {
                        is ConversationsEvent.Deleted -> deletedText
                        ConversationsEvent.DeleteFailed -> deleteFailedText
                        is ConversationsEvent.Archived -> archivedText
                        is ConversationsEvent.Blocked -> blockedText
                    }
                if (pending is ConversationsEvent.Deleted) IncomingSmsNotifier.cancel(context, pending.threadId)
                // Событие считаем обработанным до показа снекбара: если экран уйдёт из
                // композиции раньше, чем снекбар закроется, событие не всплывёт повторно.
                currentOnEventHandled()
                if (pending is ConversationsEvent.DeleteFailed) {
                    snackbarHostState.showSnackbar(message)
                    return@collect
                }
                // Удаление, архивация и блокировка обратны, пока висит снекбар: окно удаления
                // живёт по таймеру, поэтому его снекбар не закрывается сам.
                val result =
                    snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = undoText,
                        withDismissAction = true,
                        duration =
                            if (pending is ConversationsEvent.Deleted) {
                                SnackbarDuration.Indefinite
                            } else {
                                SnackbarDuration.Long
                            },
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    currentOnUndo(pending)
                    performHapticFeedback(context, HapticImpact.Light)
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("CyclomaticComplexMethod") // Осознанно: каркас собирает поиск, пустые состояния и список в одном месте.
@Composable
private fun ConversationsScaffold(
    uiState: ConversationsUiState,
    isDefaultSms: Boolean,
    snackbarHostState: SnackbarHostState,
    searchMode: Boolean,
    onSearchOpen: () -> Unit,
    onSearchClose: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    onOpenSearchHit: (SearchMessageHit, ConversationSummary?) -> Unit,
    searchHits: List<SearchMessageHit>,
    onNewMessageClick: () -> Unit,
    onSetDefault: () -> Unit,
    onDeleteRequest: (ConversationSummary) -> Unit,
    onSwipeDeleteRequest: (ConversationSummary) -> Unit,
    onArchiveRequest: (ConversationSummary) -> Unit,
    onBlockRequest: (ConversationSummary) -> Unit,
    onMarkReadRequest: (ConversationSummary) -> Unit,
    onMarkUnreadRequest: (ConversationSummary) -> Unit,
    onTogglePinRequest: (ConversationSummary) -> Unit,
    onToggleMuteRequest: (ConversationSummary) -> Unit,
    onSnoozeRequest: (ConversationSummary) -> Unit,
    onCustomizeRequest: (ConversationSummary) -> Unit,
    onSaveSearch: (String) -> Unit,
    onRemoveSearch: (String) -> Unit,
    onArchiveSelected: (Set<Long>) -> Unit,
    onDeleteSelected: (Set<Long>) -> Unit,
    onMarkReadSelected: (Set<Long>) -> Unit,
    onMarkAllRead: (Set<Long>) -> Unit,
    onAssignFolderSelected: (Set<Long>) -> Unit,
    onPinSelected: (Set<Long>, Boolean) -> Unit,
    onMuteSelected: (Set<Long>, Boolean) -> Unit,
    onClearFolderSelected: (Set<Long>) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLocked: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSnoozed: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenTrash: () -> Unit,
    onFilterChange: (ConversationFilter) -> Unit,
    onFolderFilterChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    // Скольжение панели за скроллом: смена режима поиска сбрасывает панель в раскрытое состояние.
    val headerCollapse = remember(searchMode) { HeaderCollapseState() }
    // Первый кадр: фокус на самом экране. Иначе Compose отдаёт его первому
    // фокусируемому элементу — полю поиска, и приложение стартует в режиме
    // поиска с открытой клавиатурой поверх половины списка.
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        ignoreFailure { initialFocus.requestFocus() }
    }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingBatchDelete by remember { mutableStateOf<Set<Long>?>(null) }
    // Растёт при открытии поиска с клавиатуры (Ctrl+F): поле получает фокус без касания.
    var searchFocusRequest by remember { mutableStateOf(0) }
    // Фокус с клавиатуры внутри списка: на широком экране он решает, кому адресованы горячие клавиши.
    var rootHasFocus by remember { mutableStateOf(false) }
    val clearSelection = {
        selectionMode = false
        selectedIds = emptySet()
    }
    val unreadIds =
        remember(uiState.content) {
            (uiState.content as? Loadable.Content)?.data?.unreadThreadIds().orEmpty()
        }
    ScreenKeyShortcuts(
        priority = CONVERSATIONS_SHORTCUT_PRIORITY,
        isFocused = { rootHasFocus },
    ) { event ->
        val action = conversationsShortcutAction(event, searchMode, selectionMode) ?: return@ScreenKeyShortcuts false
        when (action) {
            ConversationsShortcutAction.OPEN_SEARCH -> {
                if (selectionMode) clearSelection()
                searchFocusRequest += 1
                onSearchOpen()
            }
            ConversationsShortcutAction.NEW_MESSAGE -> {
                if (selectionMode) clearSelection()
                onNewMessageClick()
            }
            ConversationsShortcutAction.CLOSE_SEARCH -> {
                onSearchClose()
                ignoreFailure { initialFocus.requestFocus() }
            }
            ConversationsShortcutAction.CLEAR_SELECTION -> {
                clearSelection()
                ignoreFailure { initialFocus.requestFocus() }
            }
        }
        true
    }
    Scaffold(
        modifier =
            modifier
                .fillMaxSize()
                .onFocusChanged { rootHasFocus = it.hasFocus }
                .focusRequester(initialFocus)
                .focusable(),
        topBar = {
            if (selectionMode) {
                ConversationsSelectionTopBar(
                    selectedCount = selectedIds.size,
                    onClose = clearSelection,
                    onAssignFolder = {
                        onAssignFolderSelected(selectedIds)
                        clearSelection()
                    },
                    onArchive = {
                        onArchiveSelected(selectedIds)
                        clearSelection()
                    },
                    onMarkRead = {
                        onMarkReadSelected(selectedIds)
                        clearSelection()
                    },
                    onDelete = { pendingBatchDelete = selectedIds },
                    onPin = {
                        onPinSelected(selectedIds, true)
                        clearSelection()
                    },
                    onUnpin = {
                        onPinSelected(selectedIds, false)
                        clearSelection()
                    },
                    onMute = {
                        onMuteSelected(selectedIds, true)
                        clearSelection()
                    },
                    onUnmute = {
                        onMuteSelected(selectedIds, false)
                        clearSelection()
                    },
                    onClearFolder = {
                        onClearFolderSelected(selectedIds)
                        clearSelection()
                    },
                )
            } else {
                ConversationsTopBar(
                    searchQuery = uiState.query,
                    isSearchMode = searchMode,
                    onSearchQueryChange = onQueryChange,
                    onSearchOpen = onSearchOpen,
                    onSearchClose = onSearchClose,
                    onSettingsClick = onOpenSettings,
                    onArchiveClick = onOpenArchive,
                    onLockedClick = onOpenLocked,
                    onBlockedClick = onOpenBlocked,
                    onStarredClick = onOpenStarred,
                    onSnoozedClick = onOpenSnoozed,
                    onMediaClick = onOpenMedia,
                    onTrashClick = onOpenTrash,
                    onSelectChats = {
                        selectionMode = true
                        selectedIds = emptySet()
                    },
                    onMarkAllRead = { onMarkAllRead(unreadIds) },
                    canMarkAllRead = unreadIds.isNotEmpty(),
                    searchFocusRequest = searchFocusRequest,
                    collapse = headerCollapse,
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewMessageClick,
                modifier = Modifier.testTag("new_message_fab"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.new_message_title),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    // Сворачивание панели отключается в поиске: там поле ввода — главный инструмент.
                    .nestedScroll(
                        rememberHeaderCollapseConnection(
                            state = headerCollapse,
                            enabled = !searchMode && uiState.content is Loadable.Content,
                        ),
                    ),
        ) {
            if (!isDefaultSms) {
                DefaultSmsBanner(
                    onSetDefault = onSetDefault,
                    modifier =
                        Modifier
                            .padding(horizontal = spacing.m)
                            .padding(top = spacing.xs),
                )
            }
            if (searchMode) {
                SearchSavedFiltersRow(
                    saved = uiState.savedSearches,
                    currentQuery = uiState.query,
                    onPick = onQueryChange,
                    onSave = onSaveSearch,
                    onRemove = onRemoveSearch,
                )
            }
            val activeContent = (uiState.content as? Loadable.Content)?.data?.active
            val showFilters =
                !searchMode &&
                    uiState.content is Loadable.Content &&
                    (
                        !activeContent.isNullOrEmpty() ||
                            uiState.filter != ConversationFilter.ALL ||
                            uiState.selectedFolderId != null ||
                            uiState.chatFolders.folders.isNotEmpty()
                    )
            if (showFilters) {
                ConversationFilterRow(
                    selected = uiState.filter,
                    onSelect = onFilterChange,
                    counts = uiState.filterCounts,
                    folders = uiState.chatFolders.folders,
                    selectedFolderId = uiState.selectedFolderId,
                    folderCounts = uiState.folderCounts,
                    onSelectFolder = onFolderFilterChange,
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                when (val content = uiState.content) {
                    Loadable.Loading -> ListSkeleton()
                    is Loadable.Error ->
                        ErrorState(
                            icon = Icons.Filled.ErrorOutline,
                            title = stringResource(R.string.conversations_load_error),
                            retryLabel = stringResource(R.string.retry),
                            onRetry = onRetry,
                        )
                    Loadable.Empty ->
                        ConversationsEmptyState(query = "", onClearSearch = onSearchClose)
                    is Loadable.Content -> {
                        val searching = searchMode && uiState.query.isNotBlank()
                        val openConversation: (ConversationSummary) -> Unit = { conversation ->
                            onOpenChat(
                                conversation.threadId,
                                conversation.primary?.address.orEmpty(),
                                conversation.title,
                                conversation.primary?.contactId,
                                conversation.isGroup,
                            )
                        }
                        when {
                            searching && content.data.active.isEmpty() && searchHits.isEmpty() ->
                                ConversationsEmptyState(query = uiState.query, onClearSearch = onSearchClose)
                            searching ->
                                ConversationSearchResults(
                                    conversations = content.data.active,
                                    hits = searchHits,
                                    query = uiState.query,
                                    onOpenChat = openConversation,
                                    onOpenHit = onOpenSearchHit,
                                    onDeleteRequest = onDeleteRequest,
                                    onSwipeDeleteRequest = onSwipeDeleteRequest,
                                    onArchiveRequest = onArchiveRequest,
                                    onBlockRequest = onBlockRequest,
                                    onMarkReadRequest = onMarkReadRequest,
                                    onMarkUnreadRequest = onMarkUnreadRequest,
                                    onTogglePin = onTogglePinRequest,
                                    onToggleMute = onToggleMuteRequest,
                                    bottomPadding = innerPadding.calculateBottomPadding() + spacing.fabClearance,
                                )
                            content.data.active.isEmpty() &&
                                (uiState.filter != ConversationFilter.ALL || uiState.selectedFolderId != null) ->
                                EmptyState(
                                    icon = Icons.Filled.SearchOff,
                                    title = stringResource(R.string.conversations_filter_empty),
                                    primaryLabel = stringResource(R.string.conversations_filter_reset),
                                    onPrimaryClick = {
                                        onFilterChange(ConversationFilter.ALL)
                                        onFolderFilterChange(null)
                                    },
                                )
                            content.data.active.isEmpty() ->
                                ConversationsEmptyState(query = "", onClearSearch = onSearchClose)
                            else ->
                                ConversationList(
                                    conversations = content.data.active,
                                    onOpenChat = openConversation,
                                    onDeleteRequest = onDeleteRequest,
                                    onSwipeDeleteRequest = onSwipeDeleteRequest,
                                    onToggleArchive = onArchiveRequest,
                                    onBlockRequest = onBlockRequest,
                                    onMarkReadRequest = onMarkReadRequest,
                                    onMarkUnreadRequest = onMarkUnreadRequest,
                                    onTogglePin = onTogglePinRequest,
                                    onToggleMute = onToggleMuteRequest,
                                    onSnoozeRequest = onSnoozeRequest,
                                    onCustomizeRequest = onCustomizeRequest,
                                    selectionMode = selectionMode,
                                    selectedIds = selectedIds,
                                    onToggleSelected = { conversation ->
                                        val id = conversation.threadId
                                        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                    },
                                    bottomPadding = innerPadding.calculateBottomPadding() + spacing.fabClearance,
                                )
                        }
                    }
                }
            }
        }
    }
    pendingBatchDelete?.let { ids ->
        ConfirmDialog(
            title = stringResource(R.string.conversations_delete_many_title, ids.size),
            text = stringResource(R.string.conversations_delete_many_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingBatchDelete = null
                onDeleteSelected(ids)
                clearSelection()
            },
            onDismiss = { pendingBatchDelete = null },
            danger = true,
        )
    }
}

@Composable
private fun PermissionGate(
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(spacing.xl),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(spacing.xxl),
            )
            Spacer(modifier = Modifier.height(spacing.m))
            Text(
                text = stringResource(R.string.permission_rationale),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(spacing.xl))
            Button(
                onClick = onAllow,
                shape = PillShape,
            ) {
                Text(stringResource(R.string.permission_allow))
            }
            Spacer(modifier = Modifier.height(spacing.xs))
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.permission_open_settings))
            }
        }
    }
}

@Composable
private fun ConversationsEmptyState(
    query: String,
    onClearSearch: () -> Unit,
) {
    if (query.isBlank()) {
        EmptyState(
            icon = Icons.AutoMirrored.Filled.Chat,
            title = stringResource(R.string.conversations_empty_title),
            description = stringResource(R.string.conversations_empty_subtitle),
        )
    } else {
        EmptyState(
            icon = Icons.Filled.SearchOff,
            title = stringResource(R.string.conversations_search_empty, query.trim()),
            primaryLabel = stringResource(R.string.action_clear_search),
            onPrimaryClick = onClearSearch,
        )
    }
}

/** Снимает уведомления отмеченных прочитанными диалогов и обновляет провайдер. */
private fun markReadAndCancelNotifications(
    context: Context,
    viewModel: ConversationsViewModel,
    ids: Set<Long>,
) {
    ids.forEach { id -> IncomingSmsNotifier.cancel(context, id) }
    viewModel.markConversationsRead(ids)
}
