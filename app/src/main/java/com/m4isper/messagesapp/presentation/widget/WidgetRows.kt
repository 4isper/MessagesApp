package com.m4isper.messagesapp.presentation.widget

import android.content.Context
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatConversationTime
import com.m4isper.messagesapp.ui.components.avatarInitial
import java.time.ZoneId
import java.util.Locale

/** Строки виджета в локали приложения: разрешаем один раз до композиции. */
internal fun widgetStrings(context: Context): WidgetStrings =
    WidgetStrings(
        title = context.getString(R.string.widget_title),
        empty = context.getString(R.string.widget_empty),
        noPermission = context.getString(R.string.widget_no_permission),
        noPermissionHint = context.getString(R.string.widget_no_permission_hint),
        unknown = context.getString(R.string.conversation_unknown),
        mmsPlaceholder = context.getString(R.string.chat_mms_placeholder),
        today = context.getString(R.string.date_today),
        yesterday = context.getString(R.string.date_yesterday),
        lockedTitle = context.getString(R.string.widget_locked_title),
        lockedHint = context.getString(R.string.widget_locked_hint),
        markRead = context.getString(R.string.notification_action_mark_read),
        markAllRead = context.getString(R.string.widget_mark_all_read),
        unreadTotal = context.getString(R.string.widget_unread_total),
        newMessage = context.getString(R.string.shortcut_new_message),
    )

/** Общее число непрочитанных в показанных строках виджета. */
internal fun widgetUnreadTotal(conversations: List<WidgetConversation>): Int = conversations.sumOf { it.unreadCount }

/** Состояние содержимого виджета по текущему списку диалогов. */
internal fun widgetStateOf(
    active: List<ConversationSummary>,
    strings: WidgetStrings,
    locale: Locale,
    zone: ZoneId,
    timePattern: String,
    locked: Boolean = false,
): MessagesWidgetState {
    if (locked) return MessagesWidgetState.Locked
    val nowMillis = System.currentTimeMillis()
    val rows =
        active
            .take(MAX_WIDGET_CONVERSATIONS)
            .map { conversation -> conversation.toWidgetRow(strings, locale, zone, timePattern, nowMillis) }
    return if (rows.isEmpty()) MessagesWidgetState.Empty else MessagesWidgetState.Content(rows)
}

private fun ConversationSummary.toWidgetRow(
    strings: WidgetStrings,
    locale: Locale,
    zone: ZoneId,
    timePattern: String,
    nowMillis: Long,
): WidgetConversation {
    val displayTitle = title.ifBlank { strings.unknown }.displayLabel()
    val displaySnippet =
        snippet.ifBlank {
            if (messageCount > 0) strings.mmsPlaceholder else ""
        }
    return WidgetConversation(
        threadId = threadId,
        address = primary?.address.orEmpty(),
        contactId = primary?.contactId,
        title = displayTitle,
        snippet = displaySnippet,
        timeText =
            formatConversationTime(
                timestampMillis = dateMillis,
                nowMillis = nowMillis,
                zone = zone,
                locale = locale,
                timePattern = timePattern,
                todayLabel = strings.today,
                yesterdayLabel = strings.yesterday,
            ),
        unreadCount = unreadCount,
        initial = avatarInitial(displayTitle),
        hasUnread = hasUnread,
    )
}
