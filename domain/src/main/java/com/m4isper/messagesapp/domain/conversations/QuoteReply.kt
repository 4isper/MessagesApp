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
    val source = original.trim()
    return if (reply.isBlank() || source.isEmpty()) {
        reply
    } else {
        val clipped =
            if (source.length > maxChars) {
                source.take(maxChars).trimEnd() + "…"
            } else {
                source
            }
        clipped.lines().joinToString("\n") { line -> "> $line" } + "\n" + reply
    }
}
