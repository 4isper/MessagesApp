package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.formatConversationTime
import com.m4isper.messagesapp.ui.components.ConversationAvatar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import java.time.ZoneId

/**
 * Строка диалога: аватар, имя, последнее сообщение, время и счётчик непрочитанных.
 * Долгое нажатие открывает меню действий с диалогом.
 */
@Composable
fun ConversationRow(
    conversation: ConversationSummary,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isArchived: Boolean = false,
    onToggleArchive: (() -> Unit)? = null,
    onBlock: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timeText =
        formatConversationTime(
            timestampMillis = conversation.dateMillis,
            nowMillis = System.currentTimeMillis(),
            zone = zone,
            locale = locale,
            todayLabel = stringResource(R.string.date_today),
            yesterdayLabel = stringResource(R.string.date_yesterday),
        )
    val title = conversation.title.ifBlank { stringResource(R.string.conversation_unknown) }
    val snippet =
        conversation.snippet.ifBlank {
            if (conversation.messageCount > 0) stringResource(R.string.chat_mms_placeholder) else ""
        }
    val unreadDescription =
        if (conversation.hasUnread) {
            stringResource(R.string.conversation_unread_a11y, conversation.unreadCount)
        } else {
            null
        }
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = { menuOpen = true },
                    ).semantics(mergeDescendants = true) {
                        if (unreadDescription != null) stateDescription = unreadDescription
                    }.testTag("conversation_${conversation.threadId}")
                    .padding(horizontal = spacing.l, vertical = spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConversationAvatar(conversation = conversation)
            Spacer(modifier = Modifier.width(spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(spacing.s))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            if (conversation.hasUnread) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (conversation.hasUnread) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (conversation.hasUnread) {
                        Spacer(modifier = Modifier.width(spacing.s))
                        UnreadBadge(count = conversation.unreadCount)
                    }
                }
            }
        }
        ConversationRowMenu(
            expanded = menuOpen,
            isArchived = isArchived,
            onDismiss = { menuOpen = false },
            onToggleArchive = onToggleArchive,
            onBlock = onBlock,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun ConversationRowMenu(
    expanded: Boolean,
    isArchived: Boolean,
    onDismiss: () -> Unit,
    onToggleArchive: (() -> Unit)?,
    onBlock: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (onToggleArchive != null) {
            val labelId =
                if (isArchived) R.string.conversations_menu_unarchive else R.string.conversations_menu_archive
            DropdownMenuItem(
                text = { Text(stringResource(labelId)) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                        contentDescription = null,
                    )
                },
                onClick = {
                    onDismiss()
                    onToggleArchive()
                },
            )
        }
        if (onBlock != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.conversations_menu_block)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Block, contentDescription = null)
                },
                onClick = {
                    onDismiss()
                    onBlock()
                },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.conversations_menu_delete)) },
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Delete, contentDescription = null)
            },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    val label = if (count > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else count.toString()
    Box(
        modifier =
            Modifier
                .defaultMinSize(minWidth = BADGE_MIN_SIZE, minHeight = BADGE_MIN_SIZE)
                .background(MaterialTheme.colorScheme.primary, PillShape)
                .padding(horizontal = BADGE_HORIZONTAL_PADDING, vertical = BADGE_VERTICAL_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

private const val MAX_BADGE_COUNT = 99
private val BADGE_MIN_SIZE = 20.dp
private val BADGE_HORIZONTAL_PADDING = 6.dp
private val BADGE_VERTICAL_PADDING = 2.dp
