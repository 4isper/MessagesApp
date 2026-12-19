package com.m4isper.messagesapp.presentation.archive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.ListSkeleton
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/**
 * Архив диалогов: строки ведут себя как в основном списке, но в меню
 * предлагают вернуть диалог из архива или удалить его.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?) -> Unit,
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
    LaunchedEffect(uiState.event) {
        when (val event = uiState.event) {
            is ArchiveEvent.Deleted -> {
                IncomingSmsNotifier.cancel(context, event.threadId)
                // Обрабатываем событие до показа снекбара, чтобы оно не всплыло повторно.
                viewModel.onEventHandled()
                snackbarHostState.showSnackbar(deletedText)
            }
            ArchiveEvent.DeleteFailed -> {
                viewModel.onEventHandled()
                snackbarHostState.showSnackbar(deleteFailedText)
            }
            null -> Unit
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.archive_title)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("archive_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.chat_back),
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
        ) {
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
                                )
                            },
                            onDeleteRequest = { pendingDelete = it },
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
