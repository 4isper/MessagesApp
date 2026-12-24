package com.m4isper.messagesapp.presentation.archive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
            ScreenTopBar(
                title = stringResource(R.string.archive_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "archive_back_button",
            )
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
            )
        ArchiveBody(
            uiState = uiState,
            actions = actions,
            topPadding = innerPadding.calculateTopPadding(),
            bottomPadding = innerPadding.calculateBottomPadding(),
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
                bottomPadding = bottomPadding,
                testTag = "archive_list",
                hits = hits,
                hitsQuery = query,
                onOpenHit = actions.onOpenHit,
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
