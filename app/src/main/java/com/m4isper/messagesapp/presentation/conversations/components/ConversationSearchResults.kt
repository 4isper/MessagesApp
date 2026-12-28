package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.ZoneId

/** Позиция чата в общем LazyColumn поиска: над ним заголовок «Чаты» и, если есть, секция сообщений. */
private fun searchChatItemIndex(
    conversations: List<ConversationSummary>,
    hitsCount: Int,
    threadIds: Set<Long>,
): Int {
    val position = conversations.indexOfFirst { conversation -> conversation.threadId in threadIds }
    if (position < 0) return -1
    return position + if (hitsCount > 0) hitsCount + 2 else 1
}

/**
 * Результаты поиска по списку: сверху найденные по тексту сообщения с фрагментом
 * и подсветкой совпадения, ниже — диалоги, совпавшие по имени или номеру.
 */
@Composable
fun ConversationSearchResults(
    conversations: List<ConversationSummary>,
    hits: List<SearchMessageHit>,
    query: String,
    onOpenChat: (ConversationSummary) -> Unit,
    onOpenHit: (SearchMessageHit, ConversationSummary?) -> Unit,
    onDeleteRequest: (ConversationSummary) -> Unit,
    onSwipeDeleteRequest: (ConversationSummary) -> Unit,
    onArchiveRequest: (ConversationSummary) -> Unit,
    onBlockRequest: (ConversationSummary) -> Unit,
    onMarkReadRequest: (ConversationSummary) -> Unit,
    onMarkUnreadRequest: (ConversationSummary) -> Unit,
    onTogglePin: (ConversationSummary) -> Unit,
    onToggleMute: (ConversationSummary) -> Unit,
    bottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
    revealThreadIds: Set<Long> = emptySet(),
    onRevealHandled: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val highlightQuery = remember(query) { parseSearchQuery(query).text }
    val byThread = conversations.associateBy { conversation -> conversation.threadId }
    val listState = rememberLazyListState()
    // Секции идут единым списком: заголовок «Сообщения» + найденные сообщения, затем
    // заголовок «Чаты» + строки диалогов. Позиция восстановленного чата считается с
    // учётом обеих секций, чтобы прокрутка попала точно в него.
    RevealRestoredItem(listState, revealThreadIds, onRevealHandled) { ids ->
        searchChatItemIndex(conversations, hits.size, ids)
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().testTag("search_results"),
        contentPadding = PaddingValues(top = spacing.xs, bottom = bottomPadding),
    ) {
        if (hits.isNotEmpty()) {
            item(key = "section-messages") {
                SearchSectionTitle(text = stringResource(R.string.search_section_messages))
            }
            items(items = hits, key = { hit -> "hit-${hit.messageKey}" }) { hit ->
                SearchHitRow(
                    hit = hit,
                    query = highlightQuery,
                    conversation = byThread[hit.threadId],
                    onClick = { onOpenHit(hit, byThread[hit.threadId]) },
                )
            }
        }
        if (conversations.isNotEmpty()) {
            item(key = "section-chats") {
                SearchSectionTitle(text = stringResource(R.string.search_section_chats))
            }
            conversationRows(
                conversations = conversations,
                onOpenChat = onOpenChat,
                onDeleteRequest = onDeleteRequest,
                onSwipeDeleteRequest = onSwipeDeleteRequest,
                onArchiveRequest = onArchiveRequest,
                onBlockRequest = onBlockRequest,
                onMarkReadRequest = onMarkReadRequest,
                onMarkUnreadRequest = onMarkUnreadRequest,
                onTogglePin = onTogglePin,
                onToggleMute = onToggleMute,
            )
        }
    }
}

private fun LazyListScope.conversationRows(
    conversations: List<ConversationSummary>,
    onOpenChat: (ConversationSummary) -> Unit,
    onDeleteRequest: (ConversationSummary) -> Unit,
    onSwipeDeleteRequest: (ConversationSummary) -> Unit,
    onArchiveRequest: (ConversationSummary) -> Unit,
    onBlockRequest: (ConversationSummary) -> Unit,
    onMarkReadRequest: (ConversationSummary) -> Unit,
    onMarkUnreadRequest: (ConversationSummary) -> Unit,
    onTogglePin: (ConversationSummary) -> Unit,
    onToggleMute: (ConversationSummary) -> Unit,
) {
    items(items = conversations, key = { conversation -> "chat-${conversation.threadId}" }) { conversation ->
        ConversationRow(
            conversation = conversation,
            onClick = { onOpenChat(conversation) },
            onDelete = { onDeleteRequest(conversation) },
            onDeleteSwipe = { onSwipeDeleteRequest(conversation) },
            onMarkRead = { onMarkReadRequest(conversation) },
            onMarkUnread = { onMarkUnreadRequest(conversation) },
            onTogglePin = { onTogglePin(conversation) },
            onToggleMute = { onToggleMute(conversation) },
            onToggleArchive = { onArchiveRequest(conversation) },
            onBlock = { onBlockRequest(conversation) },
        )
    }
}

@Composable
internal fun SearchSectionTitle(text: String) {
    val spacing = LocalSpacing.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
    )
}

@Composable
internal fun SearchHitRow(
    hit: SearchMessageHit,
    query: String,
    conversation: ConversationSummary?,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val title =
        (
            conversation?.title?.takeIf { it.isNotBlank() }
                ?: hit.senderLabel.ifBlank { hit.address }
        ).displayLabel()
    val timeText = formatMessageDateTime(hit.timestampMillis, zone, locale, timePattern)
    val highlightColor = MaterialTheme.colorScheme.primary
    val snippet = remember(hit.body, query, highlightColor) { highlightedSnippet(hit.body, query, highlightColor) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
                .testTag("search_hit_${hit.messageKey}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title.ifBlank { stringResource(R.string.conversation_unknown) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(spacing.s))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(spacing.xs))
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Фрагмент вокруг первого совпадения с подсветкой всех вхождений запроса. */
fun highlightedSnippet(
    body: String,
    query: String,
    highlightColor: Color,
    contextChars: Int = SNIPPET_CONTEXT_CHARS,
): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(body.take(SNIPPET_MAX_CHARS))
    val matchIndex = body.indexOf(needle, ignoreCase = true)
    val start =
        if (matchIndex < 0) {
            0
        } else {
            (matchIndex - contextChars).coerceAtLeast(0)
        }
    val end = (start + SNIPPET_MAX_CHARS).coerceAtMost(body.length)
    val prefix = if (start > 0) ELLIPSIS else ""
    val suffix = if (end < body.length) ELLIPSIS else ""
    val visible = body.substring(start, end)
    val highlight = SpanStyle(fontWeight = FontWeight.SemiBold, color = highlightColor)
    return buildAnnotatedString {
        append(prefix)
        var cursor = 0
        while (cursor <= visible.length - needle.length) {
            val found = visible.indexOf(needle, cursor, ignoreCase = true)
            if (found < 0) break
            append(visible.substring(cursor, found))
            pushStyle(highlight)
            append(visible.substring(found, found + needle.length))
            pop()
            cursor = found + needle.length
        }
        append(visible.substring(cursor))
        append(suffix)
    }
}

private const val SNIPPET_CONTEXT_CHARS = 24
private const val SNIPPET_MAX_CHARS = 140
private const val ELLIPSIS = "…"
