package com.m4isper.messagesapp.presentation.archive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.conversations.components.ChatFolderAssignDialog
import com.m4isper.messagesapp.presentation.conversations.components.ConversationFilterRow
import com.m4isper.messagesapp.presentation.conversations.components.ConversationList
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.ListSkeleton
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.components.performHapticFeedback
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.flow.filterNotNull

/**
 * Архив диалогов: строки ведут себя как в основном списке, но в меню
 * предлагают вернуть диалог из архива или удалить его. Поиск ищет по
 * названиям, номерам и сообщениям только среди архивных чатов.
 */
@Suppress("CyclomaticComplexMethod") // Осознанно: экран собирает поиск, фильтр папок, выбор и диалоги в одном месте.
@Composable
fun ArchiveScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ArchiveViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<ConversationSummary?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingDeleteIds by remember { mutableStateOf<Set<Long>?>(null) }
    var pendingFolderIds by remember { mutableStateOf<Set<Long>?>(null) }
    val clearSelection = {
        selectionMode = false
        selectedIds = emptySet()
    }
    LaunchedEffect(uiState.query, uiState.selectedFolderId) {
        selectionMode = false
        selectedIds = emptySet()
    }
    val hasSelectable =
        (uiState.content as? Loadable.Content)?.data?.isNotEmpty() == true ||
            uiState.searchHits.isNotEmpty()

    val deletedText = stringResource(R.string.conversations_deleted)
    val deleteFailedText = stringResource(R.string.conversations_delete_failed)
    val undoText = stringResource(R.string.action_undo)
    val currentEvent by rememberUpdatedState(uiState.event)
    // Удаление отложенное: пока открыто окно отмены, снекбар предлагает «Отменить»,
    // а когда таймер истёк и провайдер уже чистится — окно гасит снекбар.
    // Эффект не перезапускается на сброс события в null: иначе показ снекбара
    // отменялся бы вместе с корутиной эффекта.
    LaunchedEffect(Unit) {
        snapshotFlow { currentEvent }
            .filterNotNull()
            .collect { event ->
                viewModel.onEventHandled()
                if (event is ArchiveEvent.DeleteFailed) {
                    snackbarHostState.showSnackbar(deleteFailedText)
                    return@collect
                }
                val result =
                    snackbarHostState.showSnackbar(
                        message = deletedText,
                        actionLabel = undoText,
                        withDismissAction = true,
                        duration = SnackbarDuration.Indefinite,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.undoDelete()
                    performHapticFeedback(context, HapticImpact.Light)
                }
            }
    }
    LaunchedEffect(uiState.deleteWindow?.closing) {
        if (uiState.deleteWindow?.closing == true) {
            snackbarHostState.currentSnackbarData?.dismiss()
            viewModel.deleteWindowClosed()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (selectionMode) {
                ArchiveSelectionTopBar(
                    selectedCount = selectedIds.size,
                    onClose = clearSelection,
                    onAssignFolder = { if (selectedIds.isNotEmpty()) pendingFolderIds = selectedIds },
                    onUnarchive = {
                        viewModel.unarchiveConversations(selectedIds)
                        clearSelection()
                    },
                    onDelete = { if (selectedIds.isNotEmpty()) pendingDeleteIds = selectedIds },
                )
            } else {
                ScreenTopBar(
                    title = stringResource(R.string.archive_title),
                    showBackButton = showBackButton,
                    onBack = onBack,
                    backTestTag = "archive_back_button",
                    actions = {
                        if (hasSelectable) {
                            IconButton(
                                onClick = {
                                    selectionMode = true
                                    selectedIds = emptySet()
                                },
                                modifier = Modifier.testTag("archive_select"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SelectAll,
                                    contentDescription = stringResource(R.string.conversations_menu_select_chats),
                                )
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.testTag("undo_snackbar"),
            )
        },
    ) { innerPadding ->
        val actions =
            ArchiveActions(
                onOpenChat = onOpenChat,
                onOpenHit = { hit ->
                    onOpenChat(
                        hit.threadId,
                        hit.address,
                        hit.senderLabel.ifBlank { hit.address },
                        null,
                        false,
                    )
                },
                onQueryChange = viewModel::setQuery,
                onSelectFolder = viewModel::setFolderFilter,
                onClearFilters = viewModel::clearFilters,
                onDeleteRequest = { pendingDelete = it },
                onSwipeDelete = { conversation ->
                    IncomingSmsNotifier.cancel(context, conversation.threadId)
                    viewModel.deleteConversation(conversation.threadId)
                },
                onUnarchive = { conversation -> viewModel.unarchive(conversation.threadId) },
                revealThreadIds = uiState.revealThreadIds,
                onRevealHandled = viewModel::onRevealHandled,
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                onToggleSelected = { conversation ->
                    val id = conversation.threadId
                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                },
            )
        ArchiveBody(
            uiState = uiState,
            actions = actions,
            topPadding = innerPadding.calculateTopPadding(),
            bottomPadding = innerPadding.calculateBottomPadding(),
        )
    }

    pendingFolderIds?.let { ids ->
        ChatFolderAssignDialog(
            folders = uiState.chatFolders.folders,
            onPick = { folderId ->
                pendingFolderIds = null
                viewModel.assignFolderToThreads(ids, folderId)
                clearSelection()
            },
            onDismiss = { pendingFolderIds = null },
        )
    }

    pendingDeleteIds?.let { ids ->
        ConfirmDialog(
            title = stringResource(R.string.conversations_delete_many_title, ids.size),
            text = stringResource(R.string.conversations_delete_many_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingDeleteIds = null
                ids.forEach { id -> IncomingSmsNotifier.cancel(context, id) }
                viewModel.deleteConversations(ids)
                clearSelection()
            },
            onDismiss = { pendingDeleteIds = null },
            danger = true,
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
                IncomingSmsNotifier.cancel(context, conversation.threadId)
                viewModel.deleteConversation(conversation.threadId)
            },
            onDismiss = { pendingDelete = null },
            danger = true,
        )
    }
}

private data class ArchiveActions(
    val onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    val onOpenHit: (SearchMessageHit) -> Unit,
    val onQueryChange: (String) -> Unit,
    val onSelectFolder: (String?) -> Unit,
    val onClearFilters: () -> Unit,
    val onDeleteRequest: (ConversationSummary) -> Unit,
    val onSwipeDelete: (ConversationSummary) -> Unit,
    val onUnarchive: (ConversationSummary) -> Unit,
    val revealThreadIds: Set<Long> = emptySet(),
    val onRevealHandled: () -> Unit = {},
    val selectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val onToggleSelected: (ConversationSummary) -> Unit = {},
)

@Composable
private fun ArchiveBody(
    uiState: ArchiveUiState,
    actions: ArchiveActions,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    val spacing = LocalSpacing.current
    ReadingColumn(modifier = Modifier.padding(top = topPadding)) {
        Column(modifier = Modifier.fillMaxSize()) {
            ArchiveSearchField(query = uiState.query, onQueryChange = actions.onQueryChange)
            if (uiState.selectedFolderId != null || uiState.chatFolders.folders.isNotEmpty()) {
                ConversationFilterRow(
                    selected = ConversationFilter.ALL,
                    onSelect = {},
                    folders = uiState.chatFolders.folders,
                    selectedFolderId = uiState.selectedFolderId,
                    folderCounts = uiState.folderCounts,
                    onSelectFolder = actions.onSelectFolder,
                    showSmartFilters = false,
                )
            }
            ArchiveContent(
                content = uiState.content,
                query = uiState.query,
                hits = uiState.searchHits,
                filteredByFolder = uiState.selectedFolderId != null,
                actions = actions,
                bottomPadding = bottomPadding + spacing.m,
            )
        }
    }
}

@Composable
private fun ArchiveSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.archive_search_hint)) },
        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("archive_search_clear"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }
        },
        singleLine = true,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("archive_search"),
    )
}

@Composable
private fun ArchiveContent(
    content: Loadable<List<ConversationSummary>>,
    query: String,
    hits: List<SearchMessageHit>,
    filteredByFolder: Boolean,
    actions: ArchiveActions,
    bottomPadding: Dp,
) {
    when (content) {
        Loadable.Loading -> ListSkeleton()
        is Loadable.Error ->
            ErrorState(
                icon = Icons.Filled.Archive,
                title = stringResource(R.string.archive_load_error),
            )
        Loadable.Empty -> ArchiveEmptyState()
        is Loadable.Content ->
            ArchiveListOrEmpty(
                conversations = content.data,
                query = query,
                hits = hits,
                filteredByFolder = filteredByFolder,
                actions = actions,
                bottomPadding = bottomPadding,
            )
    }
}

@Composable
private fun ArchiveListOrEmpty(
    conversations: List<ConversationSummary>,
    query: String,
    hits: List<SearchMessageHit>,
    filteredByFolder: Boolean,
    actions: ArchiveActions,
    bottomPadding: Dp,
) {
    val searching = query.isNotBlank()
    when {
        conversations.isEmpty() && hits.isEmpty() && searching ->
            EmptyState(
                icon = Icons.Filled.SearchOff,
                title = stringResource(R.string.archive_search_empty),
                primaryLabel = stringResource(R.string.conversations_filter_reset),
                onPrimaryClick = actions.onClearFilters,
            )
        conversations.isEmpty() && hits.isEmpty() && filteredByFolder ->
            EmptyState(
                icon = Icons.Filled.Archive,
                title = stringResource(R.string.conversations_filter_empty),
                primaryLabel = stringResource(R.string.conversations_filter_reset),
                onPrimaryClick = actions.onClearFilters,
            )
        conversations.isEmpty() && hits.isEmpty() -> ArchiveEmptyState()
        else ->
            ConversationList(
                conversations = conversations,
                onOpenChat = { conversation ->
                    actions.onOpenChat(
                        conversation.threadId,
                        conversation.primary?.address.orEmpty(),
                        conversation.title,
                        conversation.primary?.contactId,
                        conversation.isGroup,
                    )
                },
                onDeleteRequest = actions.onDeleteRequest,
                onSwipeDeleteRequest = actions.onSwipeDelete,
                isArchived = true,
                onToggleArchive = actions.onUnarchive,
                selectionMode = actions.selectionMode,
                selectedIds = actions.selectedIds,
                onToggleSelected = actions.onToggleSelected,
                bottomPadding = bottomPadding,
                testTag = "archive_list",
                hits = hits,
                hitsQuery = query,
                onOpenHit = actions.onOpenHit,
                revealThreadIds = actions.revealThreadIds,
                onRevealHandled = actions.onRevealHandled,
            )
    }
}

@Composable
private fun ArchiveEmptyState() {
    EmptyState(
        icon = Icons.Filled.Archive,
        title = stringResource(R.string.archive_empty_title),
        description = stringResource(R.string.archive_empty_subtitle),
    )
}

/** Верхняя панель режима выбора архива: папка, разархивация и удаление выбранных чатов. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveSelectionTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onAssignFolder: () -> Unit,
    onUnarchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val hasSelection = selectedCount > 0
    TopAppBar(
        modifier = Modifier.testTag("archive_selection_top_bar"),
        navigationIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("archive_selection_close"),
            ) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
            }
        },
        title = {
            Text(
                text = stringResource(R.string.selection_count, selectedCount),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        actions = {
            IconButton(
                onClick = onAssignFolder,
                enabled = hasSelection,
                modifier = Modifier.testTag("archive_selection_folder"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = stringResource(R.string.conversations_move_to_folder),
                )
            }
            IconButton(
                onClick = onUnarchive,
                enabled = hasSelection,
                modifier = Modifier.testTag("archive_selection_unarchive"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Unarchive,
                    contentDescription = stringResource(R.string.conversations_menu_unarchive),
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = hasSelection,
                modifier = Modifier.testTag("archive_selection_delete"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.conversations_menu_delete),
                )
            }
        },
    )
}
