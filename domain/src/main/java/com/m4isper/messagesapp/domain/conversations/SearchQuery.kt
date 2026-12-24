package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.SearchMessageHit
import java.time.LocalDate
import java.time.ZoneId

/**
 * Разобранный поисковый запрос с операторами: `от:`, `есть:вложение`, `есть:фото`,
 * `непрочитанные`, `избранные`, `папка:`, `после:`, `до:`.
 */
data class SearchQuery(
    val text: String = "",
    val from: String? = null,
    val hasAttachment: Boolean = false,
    val hasPhoto: Boolean = false,
    val unreadOnly: Boolean = false,
    val isStarred: Boolean = false,
    /** Имя папки чатов из оператора `папка:`/`folder:`. */
    val folder: String? = null,
    val afterMillis: Long? = null,
    /** Исключительная верхняя граница: включает весь день `до:` включительно. */
    val beforeMillis: Long? = null,
) {
    val isEmpty: Boolean
        get() =
            text.isBlank() &&
                from.isNullOrBlank() &&
                !hasAttachment &&
                !hasPhoto &&
                !unreadOnly &&
                !isStarred &&
                folder.isNullOrBlank() &&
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
    private var hasPhoto = false
    private var unreadOnly = false
    private var isStarred = false
    private var folder: String? = null
    private var afterMillis: Long? = null
    private var beforeMillis: Long? = null

    fun applyToken(token: String) {
        val lower = token.lowercase()
        when {
            lower.startsWith("от:") || lower.startsWith("from:") -> applyFrom(token)
            applyFlag(lower) -> Unit
            lower.startsWith("папка:") || lower.startsWith("folder:") -> applyFolder(token)
            lower.startsWith("после:") || lower.startsWith("after:") -> applyDate(token, before = false)
            lower.startsWith("до:") || lower.startsWith("before:") -> applyDate(token, before = true)
            else -> textTokens += token
        }
    }

    private fun applyFlag(lower: String): Boolean =
        when (lower) {
            "есть:вложение", "has:attachment" -> {
                hasAttachment = true
                true
            }
            "есть:фото", "has:photo" -> {
                hasPhoto = true
                true
            }
            "непрочитанные", "is:unread" -> {
                unreadOnly = true
                true
            }
            "избранные", "is:starred" -> {
                isStarred = true
                true
            }
            else -> false
        }

    fun build(): SearchQuery =
        SearchQuery(
            text = textTokens.joinToString(separator = " "),
            from = from,
            hasAttachment = hasAttachment,
            hasPhoto = hasPhoto,
            unreadOnly = unreadOnly,
            isStarred = isStarred,
            folder = folder,
            afterMillis = afterMillis,
            beforeMillis = beforeMillis,
        )

    private fun applyFrom(token: String) {
        val value = token.substringAfter(DATE_SEPARATOR).trim()
        if (value.isNotEmpty()) from = value else textTokens += token
    }

    private fun applyFolder(token: String) {
        val value = token.substringAfter(DATE_SEPARATOR).trim()
        if (value.isNotEmpty()) folder = value else textTokens += token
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

/** Подходит ли найденное сообщение под операторы запроса. */
fun SearchQuery.matchesHit(hit: SearchMessageHit): Boolean =
    hitFromMatches(hit) && hitAttachmentMatches(hit) && hitFlagsMatch(hit)

private fun SearchQuery.hitFromMatches(hit: SearchMessageHit): Boolean =
    from.isNullOrBlank() ||
        hit.address.contains(from, ignoreCase = true) ||
        hit.senderLabel.contains(from, ignoreCase = true)

private fun SearchQuery.hitAttachmentMatches(hit: SearchMessageHit): Boolean =
    (!hasAttachment || (hit.isMms && hit.hasAttachment)) &&
        (!hasPhoto || (hit.isMms && hit.hasPhoto))

private fun SearchQuery.hitFlagsMatch(hit: SearchMessageHit): Boolean =
    (!unreadOnly || !hit.isRead) &&
        (afterMillis == null || hit.timestampMillis >= afterMillis) &&
        (beforeMillis == null || hit.timestampMillis < beforeMillis)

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
