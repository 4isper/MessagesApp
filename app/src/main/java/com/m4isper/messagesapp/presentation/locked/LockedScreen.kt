package com.m4isper.messagesapp.presentation.locked

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import com.m4isper.messagesapp.presentation.security.AppLockScreen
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
 * Закрытые чаты: до ввода PIN или биометрии экран заперт, после — показывает
 * спрятанные из общего списка диалоги, как архив, с удалением и отменой.
 */
@Composable
fun LockedScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: LockedViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<ConversationSummary?>(null) }

    val deletedText = stringResource(R.string.conversations_deleted)
    val deleteFailedText = stringResource(R.string.conversations_delete_failed)
    val undoText = stringResource(R.string.action_undo)
    LockedEventEffect(
        event = uiState.event,
        snackbarHostState = snackbarHostState,
        onEventHandled = viewModel::onEventHandled,
        onUndo = viewModel::undoDelete,
        deletedText = deletedText,
        deleteFailedText = deleteFailedText,
        undoText = undoText,
    )
    LaunchedEffect(uiState.deleteWindow?.closing) {
        if (uiState.deleteWindow?.closing == true) {
            snackbarHostState.currentSnackbarData?.dismiss()
            viewModel.deleteWindowClosed()
        }
    }

    if (!uiState.ready) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {}
        return
    }
    if (!uiState.unlocked && uiState.appLockEnabled) {
        AppLockScreen(
            pinHash = uiState.pinHash,
            onUnlocked = viewModel::unlock,
            biometricsEnabled = uiState.biometricsEnabled,
            modifier = modifier,
        )
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.locked_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "locked_back_button",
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
                        icon = Icons.Filled.Lock,
                        title = stringResource(R.string.locked_load_error),
                    )
                Loadable.Empty -> LockedEmptyState()
                is Loadable.Content ->
                    if (content.data.isEmpty()) {
                        LockedEmptyState()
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
                            bottomPadding = innerPadding.calculateBottomPadding() + spacing.m,
                            testTag = "locked_list",
                            revealThreadIds = uiState.revealThreadIds,
                            onRevealHandled = viewModel::onRevealHandled,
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
private fun LockedEventEffect(
    event: LockedEvent?,
    snackbarHostState: SnackbarHostState,
    onEventHandled: () -> Unit,
    onUndo: () -> Unit,
    deletedText: String,
    deleteFailedText: String,
    undoText: String,
) {
    val context = LocalContext.current
    val currentEvent by rememberUpdatedState(event)
    val currentOnEventHandled by rememberUpdatedState(onEventHandled)
    val currentOnUndo by rememberUpdatedState(onUndo)
    // Событие — одноразовый сигнал: эффект не перезапускается на сброс event в null,
    // иначе показ снекбара отменялся бы вместе с корутиной эффекта.
    LaunchedEffect(Unit) {
        snapshotFlow { currentEvent }
            .filterNotNull()
            .collect { pending ->
                currentOnEventHandled()
                if (pending is LockedEvent.DeleteFailed) {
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
                    currentOnUndo()
                    performHapticFeedback(context, HapticImpact.Light)
                }
            }
    }
}

@Composable
private fun LockedEmptyState() {
    EmptyState(
        icon = Icons.Filled.Lock,
        title = stringResource(R.string.locked_empty_title),
        description = stringResource(R.string.locked_empty_subtitle),
    )
}
