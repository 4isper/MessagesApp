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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.presentation.common.contacts.dialNumber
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
import com.m4isper.messagesapp.ui.components.SwipeAvailability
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
    onMarkUnread: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
    onSnooze: (() -> Unit)? = null,
    onCustomize: (() -> Unit)? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelected: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val swipe = LocalSwipeActions.current
    // Направление живёт, только если выбранное действие применимо к диалогу:
    // «Прочитано» у прочитанного, «Непрочитано» у непрочитанного,
    // блокировка в архиве направление выключают.
    val availability =
        SwipeAvailability(
            isArchived = isArchived,
            canArchive = onToggleArchive != null,
            canDelete = true,
            canBlock = onBlock != null,
            canMarkRead = onMarkRead != null && conversation.hasUnread,
            canMarkUnread = onMarkUnread != null && !conversation.hasUnread,
            canCall = conversation.primary?.address?.isNotBlank() == true,
            canPin = onTogglePin != null,
            canMute = onToggleMute != null,
        )
    val startAction = swipe.start.availableWith(availability)
    val endAction = swipe.end.availableWith(availability)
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
            onMarkRead = onMarkRead,
            onMarkUnread = onMarkUnread,
            onTogglePin = onTogglePin,
            onToggleMute = onToggleMute,
            onSnooze = onSnooze,
            onCustomize = onCustomize,
            selectionMode = selectionMode,
            selected = selected,
            onToggleSelected = onToggleSelected,
            modifier = rowModifier,
        )
        return
    }

    SwipeableConversationCard(
        startAction = startAction,
        endAction = endAction,
        isArchived = isArchived,
        pinned = conversation.pinned,
        muted = conversation.muted,
        onSwipe = { action ->
            performSwipeAction(
                context = context,
                action = action,
                onArchive = onToggleArchive,
                onDelete = onDeleteSwipe,
                onBlock = onBlock,
                onMarkRead = onMarkRead,
                onMarkUnread = onMarkUnread,
                onCall = {
                    conversation.primary?.address?.takeIf { it.isNotBlank() }?.let { number ->
                        dialNumber(context, number)
                    }
                },
                onPin = onTogglePin,
                onMute = onToggleMute,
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
            onMarkRead = onMarkRead,
            onMarkUnread = onMarkUnread,
            onTogglePin = onTogglePin,
            onToggleMute = onToggleMute,
            onSnooze = onSnooze,
            onCustomize = onCustomize,
            selectionMode = selectionMode,
            selected = selected,
            onToggleSelected = onToggleSelected,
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
    pinned: Boolean,
    muted: Boolean,
    onSwipe: (SwipeAction) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    // Состояние свайпа не переживает уход строки из списка. rememberSwipeToDismissBoxState
    // сохраняется через rememberSaveable, а LazyColumn хранит saveable-состояние элементов
    // по ключу: возвращённая «Отменить» строка восстановилась бы уже в dismissed-состоянии,
    // SwipeToDismissBox тут же снова вызвал бы onDismiss и повторно архивировал или удалил
    // бы диалог — строка «мигала» и пропадала.
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipeState =
        remember {
            SwipeToDismissBoxState(
                initialValue = SwipeToDismissBoxValue.Settled,
                positionalThreshold = positionalThreshold,
            )
        }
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
                pinned = pinned,
                muted = muted,
                alignEnd = swipeState.dismissDirection == SwipeToDismissBoxValue.EndToStart,
                modifier = Modifier.fillMaxSize(),
            )
        },
        content = content,
    )
}

/** Выполняет выбранное действие; блокировка и удаление откликаются средним тактильным импульсом. */
@Suppress("LongParameterList") // Осознанно: свайп умеет выполнять каждое действие строки.
private fun performSwipeAction(
    context: Context,
    action: SwipeAction,
    onArchive: (() -> Unit)?,
    onDelete: () -> Unit,
    onBlock: (() -> Unit)?,
    onMarkRead: (() -> Unit)?,
    onMarkUnread: (() -> Unit)?,
    onCall: (() -> Unit)?,
    onPin: (() -> Unit)?,
    onMute: (() -> Unit)?,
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
        SwipeAction.MARK_UNREAD -> {
            performHapticFeedback(context, HapticImpact.Light)
            onMarkUnread?.invoke()
        }
        SwipeAction.CALL -> {
            performHapticFeedback(context, HapticImpact.Light)
            onCall?.invoke()
        }
        SwipeAction.PIN -> {
            performHapticFeedback(context, HapticImpact.Light)
            onPin?.invoke()
        }
        SwipeAction.MUTE -> {
            performHapticFeedback(context, HapticImpact.Light)
            onMute?.invoke()
        }
        SwipeAction.NONE -> Unit
    }
}

@Composable
private fun SwipeActionBackground(
    action: SwipeAction,
    archived: Boolean,
    pinned: Boolean,
    muted: Boolean,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    if (action == SwipeAction.NONE) return
    val spacing = LocalSpacing.current
    val icon = action.icon(archived = archived, pinned = pinned, muted = muted) ?: return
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
            contentDescription = stringResource(action.labelRes(archived = archived, pinned = pinned, muted = muted)),
            color = color,
            modifier = Modifier.size(SWIPE_ICON_SIZE),
        )
    }
}

@Suppress("CyclomaticComplexMethod") // Осознанно: карточка собирает строку, флаг-иконки и режим выбора.
@Composable
private fun ConversationCardSurface(
    conversation: ConversationSummary,
    isArchived: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onToggleArchive: (() -> Unit)?,
    onBlock: (() -> Unit)?,
    onMarkRead: (() -> Unit)?,
    onMarkUnread: (() -> Unit)?,
    onTogglePin: (() -> Unit)?,
    onToggleMute: (() -> Unit)?,
    onSnooze: (() -> Unit)?,
    onCustomize: (() -> Unit)?,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelected: (() -> Unit)?,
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
    // Отдельное имя: внутри semantics{} свойство selected перекрывает параметр.
    val selectedForA11y = selected
    val menu = rememberAppMenuState()
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
        modifier =
            modifier
                .clip(MaterialTheme.shapes.medium)
                .testTag("conversation_${conversation.threadId}")
                .combinedClickable(
                    onClick = {
                        if (selectionMode) onToggleSelected?.invoke() else onClick()
                    },
                    onLongClick = {
                        if (selectionMode) {
                            onToggleSelected?.invoke()
                        } else {
                            performHapticFeedback(context, HapticImpact.Light)
                            menu.open()
                        }
                    },
                ).semantics {
                    if (unreadDescription != null) stateDescription = unreadDescription
                    // В пакетном выборе TalkBack должен объявлять, выбран ли диалог.
                    if (selectionMode) this.selected = selectedForA11y
                },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                val markColor =
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                BrandIcon(
                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    color = markColor,
                    modifier =
                        Modifier
                            .size(
                                SELECT_MARK_SIZE,
                            ).testTag("conversation_selected_${conversation.threadId}"),
                )
                Spacer(modifier = Modifier.width(spacing.s))
            } else {
                ConversationAvatar(conversation = conversation)
                Spacer(modifier = Modifier.width(spacing.m))
            }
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
                    RowFlagIcons(pinned = conversation.pinned, muted = conversation.muted)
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
                if (conversation.customNote.isNotBlank()) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = conversation.customNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("conversation_note_${conversation.threadId}"),
                    )
                }
            }
            if (!selectionMode) {
                ConversationRowMenu(
                    menu = menu,
                    threadId = conversation.threadId,
                    isArchived = isArchived,
                    hasUnread = conversation.hasUnread,
                    pinned = conversation.pinned,
                    muted = conversation.muted,
                    onToggleArchive = onToggleArchive,
                    onBlock = onBlock,
                    onMarkRead = onMarkRead,
                    onMarkUnread = onMarkUnread,
                    onTogglePin = onTogglePin,
                    onToggleMute = onToggleMute,
                    onSnooze = onSnooze,
                    onCustomize = onCustomize,
                    onDelete = onDelete,
                )
            }
        }
    }
}

@Composable
private fun RowFlagIcons(
    pinned: Boolean,
    muted: Boolean,
) {
    val spacing = LocalSpacing.current
    if (pinned) {
        Spacer(modifier = Modifier.width(spacing.xs))
        BrandIcon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = stringResource(R.string.conversation_pinned_a11y),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ROW_FLAG_ICON_SIZE),
        )
    }
    if (muted) {
        Spacer(modifier = Modifier.width(spacing.xs))
        BrandIcon(
            imageVector = Icons.Filled.NotificationsOff,
            contentDescription = stringResource(R.string.conversation_muted_a11y),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ROW_FLAG_ICON_SIZE),
        )
    }
}

@Composable
private fun RowMenuAction(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    AppMenuItem(text = text, onClick = onClick, icon = icon)
}

@Composable
private fun ConversationRowMenu(
    menu: AppMenuState,
    threadId: Long,
    isArchived: Boolean,
    hasUnread: Boolean,
    pinned: Boolean,
    muted: Boolean,
    onToggleArchive: (() -> Unit)?,
    onBlock: (() -> Unit)?,
    onMarkRead: (() -> Unit)?,
    onMarkUnread: (() -> Unit)?,
    onTogglePin: (() -> Unit)?,
    onToggleMute: (() -> Unit)?,
    onSnooze: (() -> Unit)?,
    onCustomize: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val archiveAction: (() -> Unit)? =
        onToggleArchive?.let { action ->
            {
                menu.close()
                performHapticFeedback(context, HapticImpact.Light)
                action()
            }
        }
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
            ConversationPinMuteItems(
                pinned = pinned,
                muted = muted,
                onTogglePin =
                    onTogglePin?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
                onToggleMute =
                    onToggleMute?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
            )
            ConversationOrganizeItems(
                isArchived = isArchived,
                hasUnread = hasUnread,
                onCustomize =
                    onCustomize?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
                onSnooze =
                    onSnooze?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
                onToggleArchive = archiveAction,
                onMarkRead =
                    onMarkRead?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
                onMarkUnread =
                    onMarkUnread?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
                onBlock =
                    onBlock?.let { action ->
                        {
                            menu.close()
                            action()
                        }
                    },
            )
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
private fun ConversationPinMuteItems(
    pinned: Boolean,
    muted: Boolean,
    onTogglePin: (() -> Unit)?,
    onToggleMute: (() -> Unit)?,
) {
    if (onTogglePin != null) {
        RowMenuAction(
            text = stringResource(if (pinned) R.string.conversations_menu_unpin else R.string.conversations_menu_pin),
            icon = Icons.Filled.PushPin,
            onClick = onTogglePin,
        )
    }
    if (onToggleMute != null) {
        RowMenuAction(
            text = stringResource(if (muted) R.string.conversations_menu_unmute else R.string.conversations_menu_mute),
            icon = if (muted) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
            onClick = onToggleMute,
        )
    }
}

@Composable
private fun ConversationOrganizeItems(
    isArchived: Boolean,
    hasUnread: Boolean,
    onCustomize: (() -> Unit)?,
    onSnooze: (() -> Unit)?,
    onToggleArchive: (() -> Unit)?,
    onMarkRead: (() -> Unit)?,
    onMarkUnread: (() -> Unit)?,
    onBlock: (() -> Unit)?,
) {
    if (onCustomize != null) {
        RowMenuAction(
            text = stringResource(R.string.conversations_menu_customize),
            icon = Icons.Filled.ColorLens,
            onClick = onCustomize,
        )
    }
    if (onSnooze != null) {
        RowMenuAction(
            text = stringResource(R.string.chat_menu_snooze),
            icon = Icons.Filled.Snooze,
            onClick = onSnooze,
        )
    }
    if (onToggleArchive != null) {
        RowMenuAction(
            text =
                stringResource(
                    if (isArchived) R.string.conversations_menu_unarchive else R.string.conversations_menu_archive,
                ),
            icon = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
            onClick = onToggleArchive,
        )
    }
    if (onMarkRead != null && hasUnread) {
        RowMenuAction(
            text = stringResource(R.string.notification_action_mark_read),
            icon = Icons.Filled.MarkChatRead,
            onClick = onMarkRead,
        )
    }
    if (onMarkUnread != null && !hasUnread) {
        RowMenuAction(
            text = stringResource(R.string.conversations_menu_mark_unread),
            icon = Icons.Filled.MarkChatUnread,
            onClick = onMarkUnread,
        )
    }
    if (onBlock != null) {
        RowMenuAction(
            text = stringResource(R.string.conversations_menu_block),
            icon = Icons.Filled.Block,
            onClick = onBlock,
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
private const val SWIPE_PANEL_ALPHA = 0.16f
private val SWIPE_ICON_SIZE = 20.dp
private val ROW_FLAG_ICON_SIZE = 14.dp
private val SELECT_MARK_SIZE = 24.dp
private val BADGE_MIN_SIZE = 20.dp
private val BADGE_HORIZONTAL_PADDING = 6.dp
private val BADGE_VERTICAL_PADDING = 2.dp
