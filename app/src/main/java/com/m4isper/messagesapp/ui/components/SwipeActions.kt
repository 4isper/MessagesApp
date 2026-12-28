package com.m4isper.messagesapp.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SwipeAction

/** Действия свайпа по карточке диалога: от начала и от конца строки. */
data class SwipeActions(
    val start: SwipeAction = SwipeAction.DEFAULT_START,
    val end: SwipeAction = SwipeAction.DEFAULT_END,
)

/**
 * Действия по направлению жеста: [left] — свайп влево, [right] — свайп вправо.
 * Это направления пальца, а не стороны, где появляется панель: панель всегда
 * открывается с противоположного края.
 */
data class SwipeSides(
    val left: SwipeAction,
    val right: SwipeAction,
    /** Правый край строки — это край «начало»: в LTR да, в RTL нет. */
    val rightIsStart: Boolean,
)

/** Что свайп реально может сделать у конкретного диалога. */
data class SwipeAvailability(
    val isArchived: Boolean = false,
    val canArchive: Boolean = false,
    val canDelete: Boolean = false,
    val canBlock: Boolean = false,
    val canMarkRead: Boolean = false,
    val canMarkUnread: Boolean = false,
    val canCall: Boolean = false,
    val canPin: Boolean = false,
    val canMute: Boolean = false,
)

/**
 * Свайп-действия из настроек. Задаются один раз в корне приложения: списки читают
 * их отсюда, чтобы не протаскивать два параметра через каждый уровень.
 */
val LocalSwipeActions = staticCompositionLocalOf { SwipeActions() }

/**
 * Раскладывает края по направлениям жеста. В LTR свайп вправо ведёт от начала
 * к концу, в RTL — наоборот, поэтому края зеркалятся.
 */
internal fun SwipeActions.sides(rtl: Boolean): SwipeSides =
    if (rtl) {
        SwipeSides(left = start, right = end, rightIsStart = false)
    } else {
        SwipeSides(left = end, right = start, rightIsStart = true)
    }

/** Подпись действия для настроек и подсветки свайпа; в архиве архивное действие — «Вернуть». */
@StringRes
internal fun SwipeAction.labelRes(
    archived: Boolean = false,
    pinned: Boolean = false,
    muted: Boolean = false,
): Int =
    when (this) {
        SwipeAction.ARCHIVE ->
            if (archived) R.string.conversations_menu_unarchive else R.string.conversations_menu_archive
        SwipeAction.PIN -> if (pinned) R.string.conversations_menu_unpin else R.string.conversations_menu_pin
        SwipeAction.MUTE -> if (muted) R.string.conversations_menu_unmute else R.string.conversations_menu_mute
        else -> staticLabelRes()
    }

@StringRes
private fun SwipeAction.staticLabelRes(): Int =
    when (this) {
        SwipeAction.DELETE -> R.string.delete
        SwipeAction.BLOCK -> R.string.conversations_menu_block
        SwipeAction.MARK_READ -> R.string.notification_action_mark_read
        SwipeAction.MARK_UNREAD -> R.string.conversations_menu_mark_unread
        SwipeAction.CALL -> R.string.notification_action_call
        else -> R.string.settings_swipe_none
    }

/** Иконка действия; у выключенного направления её нет. */
internal fun SwipeAction.icon(
    archived: Boolean = false,
    pinned: Boolean = false,
    muted: Boolean = false,
): ImageVector? =
    when (this) {
        SwipeAction.ARCHIVE -> if (archived) Icons.Filled.Unarchive else Icons.Filled.Archive
        SwipeAction.DELETE -> Icons.Filled.Delete
        SwipeAction.BLOCK -> Icons.Filled.Block
        SwipeAction.MARK_READ -> Icons.Filled.MarkChatRead
        SwipeAction.MARK_UNREAD -> Icons.Filled.MarkChatUnread
        SwipeAction.CALL -> Icons.Filled.Call
        SwipeAction.PIN -> Icons.Filled.PushPin
        SwipeAction.MUTE -> if (muted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications
        SwipeAction.NONE -> null
    }

/** Акцент подсветки: тот же цвет, что у панели под карточкой в списке. */
@Composable
internal fun SwipeAction.accentColor(): Color =
    when (this) {
        SwipeAction.ARCHIVE, SwipeAction.CALL -> MaterialTheme.colorScheme.primary
        SwipeAction.MARK_READ, SwipeAction.MARK_UNREAD, SwipeAction.PIN -> MaterialTheme.colorScheme.tertiary
        SwipeAction.BLOCK, SwipeAction.MUTE -> MaterialTheme.colorScheme.secondary
        SwipeAction.DELETE -> MaterialTheme.colorScheme.error
        SwipeAction.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/**
 * Что свайп может сделать у конкретного диалога: действие без подходящего
 * контекста превращается в [SwipeAction.NONE], и направление не включается.
 * В архиве архивное действие возвращает диалог в список, прочие (кроме звонка)
 * не блокируют, не меняют прочтение и не трогают закрепление.
 */
internal fun SwipeAction.availableWith(availability: SwipeAvailability): SwipeAction {
    val archivedBlocked = availability.isArchived && this in ARCHIVE_DISABLED
    val allowed = canPerform(availability) && !archivedBlocked
    return if (allowed) this else SwipeAction.NONE
}

private fun SwipeAction.canPerform(availability: SwipeAvailability): Boolean =
    when (this) {
        SwipeAction.ARCHIVE -> availability.canArchive
        SwipeAction.DELETE -> availability.canDelete
        SwipeAction.BLOCK -> availability.canBlock
        SwipeAction.MARK_READ -> availability.canMarkRead
        SwipeAction.MARK_UNREAD -> availability.canMarkUnread
        SwipeAction.CALL -> availability.canCall
        SwipeAction.PIN -> availability.canPin
        SwipeAction.MUTE -> availability.canMute
        SwipeAction.NONE -> false
    }

/** Действия, которые в архиве недоступны: там важны только звонок, удаление и возврат. */
private val ARCHIVE_DISABLED =
    setOf(SwipeAction.BLOCK, SwipeAction.MARK_READ, SwipeAction.MARK_UNREAD, SwipeAction.PIN, SwipeAction.MUTE)
