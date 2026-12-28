package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Позиция чата в LazyColumn с учётом секции найденных сообщений над списком диалогов. */
private fun conversationItemIndex(
    conversations: List<ConversationSummary>,
    hitsCount: Int,
    threadIds: Set<Long>,
): Int {
    val position = conversations.indexOfFirst { conversation -> conversation.threadId in threadIds }
    if (position < 0) return -1
    return position + if (hitsCount > 0) hitsCount + 1 else 0
}

/**
 * Список диалогов карточками. Общий для основного списка и архива:
 * набор действий в меню строки и свайпе задаётся переданными колбэками.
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
    onSwipeDeleteRequest: (ConversationSummary) -> Unit = onDeleteRequest,
    onMarkReadRequest: ((ConversationSummary) -> Unit)? = null,
    onMarkUnreadRequest: ((ConversationSummary) -> Unit)? = null,
    onTogglePin: ((ConversationSummary) -> Unit)? = null,
    onToggleMute: ((ConversationSummary) -> Unit)? = null,
    onSnoozeRequest: ((ConversationSummary) -> Unit)? = null,
    onCustomizeRequest: ((ConversationSummary) -> Unit)? = null,
    selectionMode: Boolean = false,
    selectedIds: Set<Long> = emptySet(),
    onToggleSelected: ((ConversationSummary) -> Unit)? = null,
    bottomPadding: Dp = 0.dp,
    testTag: String = "conversation_list",
    hits: List<SearchMessageHit> = emptyList(),
    hitsQuery: String = "",
    onOpenHit: ((SearchMessageHit) -> Unit)? = null,
    revealThreadIds: Set<Long> = emptySet(),
    onRevealHandled: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val highlightQuery = remember(hitsQuery) { parseSearchQuery(hitsQuery).text }
    val listState = rememberLazyListState()
    RevealRestoredItem(listState, revealThreadIds, onRevealHandled) { ids ->
        conversationItemIndex(conversations, hits.size, ids)
    }
    KeepNewTopConversationsVisible(listState, conversations)
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().testTag(testTag),
        contentPadding = PaddingValues(top = spacing.xs, bottom = bottomPadding),
    ) {
        if (hits.isNotEmpty()) {
            item(key = "search-hits-title") {
                SearchSectionTitle(text = stringResource(R.string.search_section_messages))
            }
            items(items = hits, key = { hit -> "search-hit-${hit.messageKey}" }) { hit ->
                SearchHitRow(
                    hit = hit,
                    query = highlightQuery,
                    conversation = null,
                    onClick = { onOpenHit?.invoke(hit) },
                )
            }
        }
        items(
            items = conversations,
            key = { conversation -> conversation.threadId },
        ) { conversation ->
            ConversationRow(
                conversation = conversation,
                onClick = { onOpenChat(conversation) },
                onDelete = { onDeleteRequest(conversation) },
                onDeleteSwipe = { onSwipeDeleteRequest(conversation) },
                onMarkRead = onMarkReadRequest?.let { action -> { action(conversation) } },
                onMarkUnread = onMarkUnreadRequest?.let { action -> { action(conversation) } },
                onTogglePin = onTogglePin?.let { action -> { action(conversation) } },
                onToggleMute = onToggleMute?.let { action -> { action(conversation) } },
                onSnooze = onSnoozeRequest?.let { action -> { action(conversation) } },
                onCustomize = onCustomizeRequest?.let { action -> { action(conversation) } },
                selectionMode = selectionMode,
                selected = conversation.threadId in selectedIds,
                onToggleSelected = onToggleSelected?.let { action -> { action(conversation) } },
                isArchived = isArchived,
                onToggleArchive = onToggleArchive?.let { action -> { action(conversation) } },
                onBlock = onBlockRequest?.let { action -> { action(conversation) } },
            )
        }
    }
}
