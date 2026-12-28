package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.lazy.LazyListState
import com.m4isper.messagesapp.domain.model.Message

/**
 * Якорь непрочитанных (разделитель и стартовая позиция ленты) показывается только
 * при обычном входе в чат. Переход по уведомлению или поиску к конкретному сообщению
 * не должен перебивать фокус разделителем.
 */
internal fun unreadAnchorKey(
    firstUnreadKey: String?,
    focusMessageKey: String?,
): String? = firstUnreadKey?.takeIf { focusMessageKey == null }

/** Первое непрочитанное старше окна ленты: нужно догрузить более ранние сообщения. */
internal fun needsOlderMessagesForUnread(
    timeline: List<ChatTimelineItem>,
    messages: List<Message>,
    unreadKey: String?,
    hasOlder: Boolean,
): Boolean =
    unreadKey != null &&
        hasOlder &&
        timeline.none { item -> item is ChatTimelineItem.Bubble && item.message.stableKey == unreadKey } &&
        messages.any { message -> message.stableKey == unreadKey }

/**
 * Стартовая позиция ленты: к целевому сообщению из уведомления/поиска, иначе к самому
 * свежему. Если блок непрочитанных не помещается на экран, встаём на его начало.
 */
internal suspend fun scrollToInitialPosition(
    listState: LazyListState,
    timeline: List<ChatTimelineItem>,
    initialFocusKey: String?,
    unreadKey: String?,
    extra: Int,
) {
    val focusIndex =
        timeline.indexOfFirst { item ->
            item is ChatTimelineItem.Bubble && item.message.stableKey == initialFocusKey
        }
    if (focusIndex >= 0) {
        listState.scrollToItem(focusIndex + extra)
        return
    }
    listState.scrollToItem(timeline.lastIndex + extra)
    val unreadIndex =
        timeline.indexOfFirst { item ->
            item is ChatTimelineItem.Bubble && item.message.stableKey == unreadKey
        }
    if (unreadIndex < 0) return
    val unreadItemIndex = unreadIndex + extra
    val visibleOffset =
        listState.layoutInfo.visibleItemsInfo
            .firstOrNull { item -> item.index == unreadItemIndex }
            ?.offset
    if (shouldScrollToUnread(unreadItemIndex, visibleOffset)) {
        listState.scrollToItem(unreadItemIndex)
    }
}
