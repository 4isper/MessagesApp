package com.m4isper.messagesapp.domain.conversations

/** Сколько символов исходного сообщения попадает в цитату ответа. */
const val QUOTE_MAX_CHARS = 140

/**
 * Текст ответа с цитатой исходного сообщения: каждая строка цитаты
 * начинается с «> », длинная цитата обрезается с многоточием.
 * Пустой ответ или пустой оригинал возвращаются без изменений.
 */
fun quotedReplyBody(
    original: String,
    reply: String,
    maxChars: Int = QUOTE_MAX_CHARS,
): String {
    if (reply.isBlank()) return reply
    val source = original.trim()
    if (source.isEmpty()) return reply
    val clipped =
        if (source.length > maxChars) {
            source.take(maxChars).trimEnd() + "…"
        } else {
            source
        }
    val quote = clipped.lines().joinToString("\n") { line -> "> $line" }
    return quote + "\n" + reply
}
