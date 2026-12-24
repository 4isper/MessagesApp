package com.m4isper.messagesapp.presentation.snooze

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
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
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.ListSkeleton
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/**
 * Отложенные диалоги: открытие строки досрочно возвращает чат в список,
 * а срок истекает сам по будильнику.
 */
@Composable
fun SnoozedScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SnoozedViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<ConversationSummary?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.snoozed_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "snoozed_back_button",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(top = innerPadding.calculateTopPadding())) {
            when (val content = uiState.content) {
                Loadable.Loading -> ListSkeleton()
                is Loadable.Error ->
                    ErrorState(
                        icon = Icons.Filled.Snooze,
                        title = stringResource(R.string.conversations_load_error),
                    )
                Loadable.Empty -> SnoozedEmptyState()
                is Loadable.Content ->
                    if (content.data.isEmpty()) {
                        SnoozedEmptyState()
                    } else {
                        ConversationList(
                            conversations = content.data,
                            onOpenChat = { conversation ->
                                viewModel.wake(conversation.threadId)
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
                            testTag = "snoozed_list",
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
private fun SnoozedEmptyState() {
    EmptyState(
        icon = Icons.Filled.Snooze,
        title = stringResource(R.string.snoozed_empty_title),
        description = stringResource(R.string.snoozed_empty_subtitle),
    )
}
