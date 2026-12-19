package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Список диалогов с аватарами и разделителями. Общий для основного списка и архива:
 * набор действий в меню строки задаётся переданными колбэками.
 */
@Composable
fun ConversationList(
    conversations: List<ConversationSummary>,
    onOpenChat: (ConversationSummary) -> Unit,
    onDeleteRequest: (ConversationSummary) -> Unit,
    modifier: Modifier = Modifier,
    isArchived: Boolean = false,
    onToggleArchive: ((ConversationSummary) -> Unit)? = null,
    onBlockRequest: ((ConversationSummary) -> Unit)? = null,
    bottomPadding: Dp = 0.dp,
    testTag: String = "conversation_list",
) {
    val spacing = LocalSpacing.current
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(testTag),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        itemsIndexed(
            items = conversations,
            key = { _, conversation -> conversation.threadId },
        ) { index, conversation ->
            ConversationRow(
                conversation = conversation,
                onClick = { onOpenChat(conversation) },
                onDelete = { onDeleteRequest(conversation) },
                isArchived = isArchived,
                onToggleArchive = onToggleArchive?.let { action -> { action(conversation) } },
                onBlock = onBlockRequest?.let { action -> { action(conversation) } },
            )
            if (index < conversations.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = spacing.l + spacing.avatarList + spacing.m),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}
