package com.m4isper.messagesapp.presentation.conversations.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatConversationTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.components.AppMenu
import com.m4isper.messagesapp.ui.components.AppMenuDivider
import com.m4isper.messagesapp.ui.components.AppMenuItem
import com.m4isper.messagesapp.ui.components.AppMenuState
import com.m4isper.messagesapp.ui.components.ConversationAvatar
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.LocalSwipeActions
import com.m4isper.messagesapp.ui.components.accentColor
import com.m4isper.messagesapp.ui.components.availableWith
import com.m4isper.messagesapp.ui.components.icon
import com.m4isper.messagesapp.ui.components.labelRes
import com.m4isper.messagesapp.ui.components.performHapticFeedback
import com.m4isper.messagesapp.ui.components.rememberAppMenuState
import com.m4isper.messagesapp.ui.theme.BrandIcon
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Строка диалога — карточка на `surfaceContainerLow` с зазором до соседних строк,
 * как строки «Контактов»: аватар, имя, последнее сообщение, время, счётчик
 * непрочитанных и overflow-меню действий. Долгое нажатие открывает то же меню,
 * свайп по карточке выполняет действие из настроек (архив, удаление, блокировка
 * или «прочитано»).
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
    onDeleteSwipe: () -> Unit = onDelete,
    onMarkRead: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val swipe = LocalSwipeActions.current
    // Направление живёт, только если выбранное действие применимо к диалогу:
    // «Прочитано» у уже прочитанного и блокировка в архиве направление выключают.
    val startAction =
        swipe.start.availableWith(
            isArchived = isArchived,
            canArchive = onToggleArchive != null,
            canDelete = true,
            canBlock = onBlock != null,
            canMarkRead = onMarkRead != null && conversation.hasUnread,
        )
    val endAction =
        swipe.end.availableWith(
            isArchived = isArchived,
            canArchive = onToggleArchive != null,
            canDelete = true,
            canBlock = onBlock != null,
            canMarkRead = onMarkRead != null && conversation.hasUnread,
        )
    // Отступ строки снаружи свайпа: панель действия живёт в границах карточки, а не экрана.
    val rowModifier = modifier.fillMaxWidth().padding(horizontal = spacing.m, vertical = spacing.xs)

    if (startAction == SwipeAction.NONE && endAction == SwipeAction.NONE) {
        ConversationCardSurface(
            conversation = conversation,
            isArchived = isArchived,
            onClick = onClick,
            onDelete = onDelete,
            onToggleArchive = onToggleArchive,
            onBlock = onBlock,
            modifier = rowModifier,
        )
        return
    }

    SwipeableConversationCard(
        startAction = startAction,
        endAction = endAction,
        isArchived = isArchived,
        onSwipe = { action ->
            performSwipeAction(
                context = context,
                action = action,
                onArchive = onToggleArchive,
                onDelete = onDeleteSwipe,
                onBlock = onBlock,
                onMarkRead = onMarkRead,
            )
        },
        modifier = rowModifier,
    ) {
        ConversationCardSurface(
            conversation = conversation,
            isArchived = isArchived,
            onClick = onClick,
            onDelete = onDelete,
            onToggleArchive = onToggleArchive,
            onBlock = onBlock,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Обёртка строки в свайп: направление включается только для доступного действия,
 * а подсветка показывает то, что сработает, ещё до отпускания пальца.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableConversationCard(
    startAction: SwipeAction,
    endAction: SwipeAction,
    isArchived: Boolean,
    onSwipe: (SwipeAction) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val swipeState = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier,
        enableDismissFromStartToEnd = startAction != SwipeAction.NONE,
        enableDismissFromEndToStart = endAction != SwipeAction.NONE,
        onDismiss = { direction: SwipeToDismissBoxValue ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> onSwipe(startAction)
                SwipeToDismissBoxValue.EndToStart -> onSwipe(endAction)
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // Строка уходит из списка сама (архив, удаление, блокировка), а «прочитано»
            // оставляет её на месте — свайп всегда возвращаем в исходное положение.
            scope.launch { swipeState.reset() }
        },
        backgroundContent = {
            SwipeActionBackground(
                action =
                    when (swipeState.dismissDirection) {
                        SwipeToDismissBoxValue.StartToEnd -> startAction
                        SwipeToDismissBoxValue.EndToStart -> endAction
                        SwipeToDismissBoxValue.Settled -> SwipeAction.NONE
                    },
                archived = isArchived,
                alignEnd = swipeState.dismissDirection == SwipeToDismissBoxValue.EndToStart,
                modifier = Modifier.fillMaxSize(),
            )
        },
        content = content,
    )
}

/** Выполняет выбранное действие; блокировка и удаление откликаются средним тактильным импульсом. */
private fun performSwipeAction(
    context: Context,
    action: SwipeAction,
    onArchive: (() -> Unit)?,
    onDelete: () -> Unit,
    onBlock: (() -> Unit)?,
    onMarkRead: (() -> Unit)?,
) {
    when (action) {
        SwipeAction.ARCHIVE -> {
            performHapticFeedback(context, HapticImpact.Light)
            onArchive?.invoke()
        }
        SwipeAction.DELETE -> {
            performHapticFeedback(context, HapticImpact.Medium)
            onDelete()
        }
        SwipeAction.BLOCK -> {
            performHapticFeedback(context, HapticImpact.Medium)
            onBlock?.invoke()
        }
        SwipeAction.MARK_READ -> {
            performHapticFeedback(context, HapticImpact.Light)
            onMarkRead?.invoke()
        }
        SwipeAction.NONE -> Unit
    }
}

@Composable
private fun SwipeActionBackground(
    action: SwipeAction,
    archived: Boolean,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    if (action == SwipeAction.NONE) return
    val spacing = LocalSpacing.current
    val icon = action.icon(archived) ?: return
    val color = action.accentColor()
    Row(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.medium)
                .background(color.copy(alpha = SWIPE_PANEL_ALPHA))
                .padding(horizontal = spacing.xl),
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandIcon(
            imageVector = icon,
            contentDescription = stringResource(action.labelRes(archived)),
            color = color,
            modifier = Modifier.size(SWIPE_ICON_SIZE),
        )
    }
}

@Composable
private fun ConversationCardSurface(
    conversation: ConversationSummary,
    isArchived: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onToggleArchive: (() -> Unit)?,
    onBlock: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timePattern = rememberTimePattern()
    val timeText =
        formatConversationTime(
            timestampMillis = conversation.dateMillis,
            nowMillis = System.currentTimeMillis(),
            zone = zone,
            locale = locale,
            timePattern = timePattern,
            todayLabel = stringResource(R.string.date_today),
            yesterdayLabel = stringResource(R.string.date_yesterday),
        )
    val title = conversation.title.ifBlank { stringResource(R.string.conversation_unknown) }.displayLabel()
    val draftText = conversation.draft?.takeIf { it.isNotBlank() }
    val snippet =
        if (draftText != null) {
            stringResource(R.string.chat_draft_prefix, draftText)
        } else {
            conversation.snippet.ifBlank {
                if (conversation.messageCount > 0) stringResource(R.string.chat_mms_placeholder) else ""
            }
        }
    val unreadDescription =
        if (conversation.hasUnread) {
            stringResource(R.string.conversation_unread_a11y, conversation.unreadCount)
        } else {
            null
        }
    val menu = rememberAppMenuState()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            modifier
                .clip(MaterialTheme.shapes.medium)
                .testTag("conversation_${conversation.threadId}")
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        performHapticFeedback(context, HapticImpact.Light)
                        menu.open()
                    },
                ).semantics {
                    if (unreadDescription != null) stateDescription = unreadDescription
                },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.m),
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
                        // При крупном шрифте имени даём две строки: обрывок из 5–7 символов нечитаем.
                        maxLines = if (LocalDensity.current.fontScale >= 1.5f) 2 else 1,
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
                            when {
                                draftText != null -> MaterialTheme.colorScheme.primary
                                conversation.hasUnread -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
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
            ConversationRowMenu(
                menu = menu,
                threadId = conversation.threadId,
                isArchived = isArchived,
                onToggleArchive = onToggleArchive,
                onBlock = onBlock,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun ConversationRowMenu(
    menu: AppMenuState,
    threadId: Long,
    isArchived: Boolean,
    onToggleArchive: (() -> Unit)?,
    onBlock: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    Box {
        IconButton(
            onClick = menu::open,
            modifier =
                Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("conversation_menu_$threadId"),
        ) {
            BrandIcon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.action_more),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(spacing.xl),
            )
        }
        AppMenu(
            expanded = menu.expanded,
            onDismissRequest = menu::close,
        ) {
            if (onToggleArchive != null) {
                val labelId =
                    if (isArchived) R.string.conversations_menu_unarchive else R.string.conversations_menu_archive
                AppMenuItem(
                    text = stringResource(labelId),
                    onClick = {
                        menu.close()
                        performHapticFeedback(context, HapticImpact.Light)
                        onToggleArchive()
                    },
                    icon = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                )
            }
            if (onBlock != null) {
                AppMenuItem(
                    text = stringResource(R.string.conversations_menu_block),
                    onClick = {
                        menu.close()
                        onBlock()
                    },
                    icon = Icons.Filled.Block,
                )
            }
            AppMenuDivider()
            AppMenuItem(
                text = stringResource(R.string.conversations_menu_delete),
                onClick = {
                    menu.close()
                    onDelete()
                },
                icon = Icons.Filled.Delete,
                destructive = true,
            )
        }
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
private const val SWIPE_PANEL_ALPHA = 0.16f
private val SWIPE_ICON_SIZE = 20.dp
private val BADGE_MIN_SIZE = 20.dp
private val BADGE_HORIZONTAL_PADDING = 6.dp
private val BADGE_VERTICAL_PADDING = 2.dp
