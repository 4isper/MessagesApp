package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import java.time.LocalDate
import java.time.ZoneId

/** Разобранный поисковый запрос с операторами: `от:`, `есть:вложение`, `непрочитанные`, `после:`, `до:`. */
data class SearchQuery(
    val text: String = "",
    val from: String? = null,
    val hasAttachment: Boolean = false,
    val unreadOnly: Boolean = false,
    val afterMillis: Long? = null,
    /** Исключительная верхняя граница: включает весь день `до:` включительно. */
    val beforeMillis: Long? = null,
) {
    val isEmpty: Boolean
        get() =
            text.isBlank() &&
                from.isNullOrBlank() &&
                !hasAttachment &&
                !unreadOnly &&
                afterMillis == null &&
                beforeMillis == null
}

private const val DATE_SEPARATOR = ':'

/** Разбирает строку поиска; неизвестные токены остаются обычным текстом. */
fun parseSearchQuery(
    raw: String,
    zone: ZoneId = ZoneId.systemDefault(),
): SearchQuery {
    val state = SearchQueryParser(zone)
    raw
        .trim()
        .split(WHITESPACE)
        .filter { it.isNotBlank() }
        .forEach(state::applyToken)
    return state.build()
}

private class SearchQueryParser(
    private val zone: ZoneId,
) {
    private val textTokens = mutableListOf<String>()
    private var from: String? = null
    private var hasAttachment = false
    private var unreadOnly = false
    private var afterMillis: Long? = null
    private var beforeMillis: Long? = null

    fun applyToken(token: String) {
        val lower = token.lowercase()
        when {
            lower.startsWith("от:") || lower.startsWith("from:") -> applyFrom(token)
            lower == "есть:вложение" || lower == "has:attachment" -> hasAttachment = true
            lower == "непрочитанные" || lower == "is:unread" -> unreadOnly = true
            lower.startsWith("после:") || lower.startsWith("after:") -> applyDate(token, before = false)
            lower.startsWith("до:") || lower.startsWith("before:") -> applyDate(token, before = true)
            else -> textTokens += token
        }
    }

    fun build(): SearchQuery =
        SearchQuery(
            text = textTokens.joinToString(separator = " "),
            from = from,
            hasAttachment = hasAttachment,
            unreadOnly = unreadOnly,
            afterMillis = afterMillis,
            beforeMillis = beforeMillis,
        )

    private fun applyFrom(token: String) {
        val value = token.substringAfter(DATE_SEPARATOR).trim()
        if (value.isNotEmpty()) from = value else textTokens += token
    }

    private fun applyDate(
        token: String,
        before: Boolean,
    ) {
        val millis = parseDay(token.substringAfter(DATE_SEPARATOR), zone)
        when {
            millis == null -> textTokens += token
            before -> beforeMillis = millis + MILLIS_PER_DAY
            else -> afterMillis = millis
        }
    }
}

/** Подходит ли диалог под разобранный запрос (вложения в списке диалогов не проверяются). */
fun SearchQuery.matchesConversation(conversation: ConversationSummary): Boolean {
    val okText = textMatches(conversation)
    val okFrom = fromMatches(conversation)
    val okUnread = !unreadOnly || conversation.hasUnread
    val okAfter = afterMillis == null || conversation.dateMillis >= afterMillis
    val okBefore = beforeMillis == null || conversation.dateMillis < beforeMillis
    return okText && okFrom && okUnread && okAfter && okBefore
}

private fun SearchQuery.textMatches(conversation: ConversationSummary): Boolean {
    val needle = text.trim()
    if (needle.isEmpty()) return true
    val inParticipants =
        conversation.participants.any { participant ->
            participant.label.contains(needle, ignoreCase = true) ||
                participant.address.contains(needle, ignoreCase = true)
        }
    return conversation.title.contains(needle, ignoreCase = true) ||
        conversation.snippet.contains(needle, ignoreCase = true) ||
        inParticipants
}

private fun SearchQuery.fromMatches(conversation: ConversationSummary): Boolean {
    val sender = from
    if (sender.isNullOrBlank()) return true
    return conversation.participants.any { participant ->
        participant.label.contains(sender, ignoreCase = true) ||
            participant.address.contains(sender, ignoreCase = true)
    }
}

/** Подходит ли найденное сообщение под операторы запроса. */
fun SearchQuery.matchesHit(hit: SearchMessageHit): Boolean {
    val fromMatches =
        from.isNullOrBlank() ||
            hit.address.contains(from, ignoreCase = true) ||
            hit.senderLabel.contains(from, ignoreCase = true)
    val attachmentMatches = !hasAttachment || (hit.isMms && hit.hasAttachment)
    val unreadMatches = !unreadOnly || !hit.isRead
    val afterMatches = afterMillis == null || hit.timestampMillis >= afterMillis
    val beforeMatches = beforeMillis == null || hit.timestampMillis < beforeMillis
    return fromMatches && attachmentMatches && unreadMatches && afterMatches && beforeMatches
}

private fun parseDay(
    value: String,
    zone: ZoneId,
): Long? =
    runCatching {
        val date =
            if ('-' in value) {
                LocalDate.parse(value)
            } else {
                val parts = value.split('.')
                require(parts.size == 3)
                LocalDate.of(parts[2].toInt(), parts[1].toInt(), parts[0].toInt())
            }
        date.atStartOfDay(zone).toInstant().toEpochMilli()
    }.getOrNull()

private val WHITESPACE = Regex("\\s+")
private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
