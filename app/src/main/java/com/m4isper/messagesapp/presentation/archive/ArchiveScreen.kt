package com.m4isper.messagesapp.presentation.archive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.format.displayLabel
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
 * предлагают вернуть диалог из архива или удалить его.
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
    val spacing = LocalSpacing.current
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
        ReadingColumn(modifier = Modifier.padding(top = innerPadding.calculateTopPadding())) {
            when (val content = uiState.content) {
                Loadable.Loading -> ListSkeleton()
                is Loadable.Error ->
                    ErrorState(
                        icon = Icons.Filled.Archive,
                        title = stringResource(R.string.archive_load_error),
                    )
                Loadable.Empty -> ArchiveEmptyState()
                is Loadable.Content ->
                    if (content.data.isEmpty()) {
                        ArchiveEmptyState()
                    } else {
                        ConversationList(
                            conversations = content.data,
                            onOpenChat = { conversation ->
                                onOpenChat(
                                    conversation.threadId,
                                    conversation.primary?.address.orEmpty(),
                                    conversation.title,
                                    conversation.primary?.contactId,
                                    conversation.isGroup,
                                )
                            },
                            onDeleteRequest = { pendingDelete = it },
                            onSwipeDeleteRequest = { conversation ->
                                IncomingSmsNotifier.cancel(context, conversation.threadId)
                                viewModel.deleteConversation(conversation.threadId)
                            },
                            isArchived = true,
                            onToggleArchive = { conversation -> viewModel.unarchive(conversation.threadId) },
                            bottomPadding = innerPadding.calculateBottomPadding() + spacing.m,
                            testTag = "archive_list",
                        )
                    }
            }
        }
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

@Composable
private fun ArchiveEmptyState() {
    EmptyState(
        icon = Icons.Filled.Archive,
        title = stringResource(R.string.archive_empty_title),
        description = stringResource(R.string.archive_empty_subtitle),
    )
}
