package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Собирает самодостаточную HTML-страницу переписок: один файл со встроенными стилями
 * и фото MMS в data-URL, без внешних ресурсов и сети. Пузыри входящих слева, исходящих
 * справа, даты разделяют дни, вложения без картинок идут подписями.
 */
fun buildHtmlExport(
    chats: List<TextExportChat>,
    exportedAtMillis: Long,
    options: TextExportOptions,
): String =
    buildString {
        append("<!DOCTYPE html><html lang=\"").append(htmlEscape(options.locale.toLanguageTag())).append("\">")
        append("<head><meta charset=\"utf-8\">")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        append("<title>").append(htmlEscape(options.header)).append("</title>")
        append(HTML_STYLE)
        append("</head><body><div class=\"wrap\">")
        append("<h1>").append(htmlEscape(options.header)).append("</h1>")
        append("<p class=\"exported\">")
            .append(htmlEscape(options.exportedAtLabel))
            .append(": ")
            .append(htmlEscape(htmlFormatExportedAt(exportedAtMillis, options)))
            .append("</p>")
        chats.forEach { chat -> appendChat(chat, options) }
        append("</div></body></html>")
    }

private fun StringBuilder.appendChat(
    chat: TextExportChat,
    options: TextExportOptions,
) {
    val title = chat.title.ifBlank { options.fallbackTitle }
    append("<section class=\"chat\"><h2>").append(htmlEscape(title)).append("</h2>")
    if (chat.messages.isEmpty()) {
        append("<p class=\"empty\">").append(htmlEscape(options.noMessagesLabel)).append("</p></section>")
        return
    }
    val dateFormatter = DateTimeFormatter.ofPattern(HTML_DATE_PATTERN, options.locale)
    val timeFormatter = DateTimeFormatter.ofPattern(options.timePattern, options.locale)
    var lastDate: LocalDate? = null
    chat.messages.sortedBy { it.timestampMillis }.forEach { message ->
        val dateTime = Instant.ofEpochMilli(message.timestampMillis).atZone(options.zone)
        val day = dateTime.toLocalDate()
        if (day != lastDate) {
            append("<div class=\"day\">").append(htmlEscape(day.format(dateFormatter))).append("</div>")
            lastDate = day
        }
        appendMessage(message, chat, title, dateTime.toLocalTime().format(timeFormatter), options)
    }
    append("</section>")
}

private fun StringBuilder.appendMessage(
    message: BackupMessage,
    chat: TextExportChat,
    title: String,
    time: String,
    options: TextExportOptions,
) {
    val direction = if (message.outgoing) "outgoing" else "incoming"
    append("<div class=\"msg ").append(direction).append("\"><div class=\"bubble\">")
    if (message.body.isNotBlank()) {
        append("<div class=\"text\">").append(htmlEscape(message.body)).append("</div>")
    }
    val sender = if (!message.outgoing && chat.isGroup) message.address.ifBlank { title } else ""
    append("<div class=\"meta\">").append(htmlEscape(time))
    if (sender.isNotEmpty()) append(" · ").append(htmlEscape(sender))
    append("</div>")
    message.attachments.forEach { attachment -> appendAttachment(attachment, options) }
    append("</div></div>")
}

private fun StringBuilder.appendAttachment(
    attachment: BackupAttachment,
    options: TextExportOptions,
) {
    val name = attachment.fileName.ifBlank { attachment.contentType }
    val data = attachment.dataBase64?.filterNot(Char::isWhitespace)
    val isImage = attachment.contentType.lowercase().startsWith("image/") && !data.isNullOrEmpty()
    if (isImage) {
        append("<img class=\"photo\" src=\"data:")
            .append(htmlEscape(attachment.contentType))
            .append(";base64,")
            .append(htmlEscape(data.orEmpty()))
            .append("\" alt=\"")
            .append(htmlEscape(name))
            .append("\">")
    } else {
        append("<span class=\"file\">")
            .append(htmlEscape(options.attachmentLabel))
            .append(' ')
            .append(htmlEscape(name))
            .append("</span>")
    }
}

private fun htmlFormatExportedAt(
    millis: Long,
    options: TextExportOptions,
): String {
    val dateTime = Instant.ofEpochMilli(millis).atZone(options.zone)
    val date = dateTime.toLocalDate().format(DateTimeFormatter.ofPattern(HTML_DATE_PATTERN, options.locale))
    val clock = dateTime.toLocalTime().format(DateTimeFormatter.ofPattern(options.timePattern, options.locale))
    return "$date, $clock"
}

internal fun htmlEscape(text: String): String =
    buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

private const val HTML_DATE_PATTERN = "d MMMM yyyy"

private const val HTML_STYLE = """<style>
:root { color-scheme: light dark; }
body { margin: 0; padding: 24px 16px; background: #eef2f3; color: #1c2328;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Arial, sans-serif; }
.wrap { max-width: 760px; margin: 0 auto; }
h1 { margin: 0 0 4px; font-size: 22px; }
.exported { margin: 0 0 20px; color: #5f6b73; font-size: 13px; }
.chat { background: #ffffff; border-radius: 16px; padding: 16px; margin: 16px 0;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.08); }
.chat h2 { margin: 0 0 12px; font-size: 18px; }
.day { text-align: center; color: #6b7780; font-size: 12px; margin: 14px 0 6px; }
.msg { display: flex; margin: 6px 0; }
.msg.incoming { justify-content: flex-start; }
.msg.outgoing { justify-content: flex-end; }
.bubble { max-width: 80%; padding: 8px 12px; border-radius: 16px; min-width: 48px; }
.incoming .bubble { background: #e8edef; border-top-left-radius: 4px; }
.outgoing .bubble { background: #cdeee9; border-top-right-radius: 4px; }
.text { white-space: pre-wrap; overflow-wrap: anywhere; font-size: 15px; line-height: 1.4; }
.meta { margin-top: 4px; font-size: 11px; color: #68757d; white-space: nowrap; }
.photo { display: block; max-width: 100%; border-radius: 10px; margin-top: 6px; }
.file { display: inline-block; margin: 6px 6px 0 0; padding: 3px 8px; border: 1px solid #cfd8dc;
  border-radius: 8px; font-size: 12px; }
.empty { color: #6b7780; font-size: 13px; margin: 0; }
@media (prefers-color-scheme: dark) {
  body { background: #0b1014; color: #e2e8ec; }
  .exported, .day, .meta, .empty { color: #93a1aa; }
  .chat { background: #151d23; box-shadow: none; }
  .incoming .bubble { background: #26323a; }
  .outgoing .bubble { background: #0f4c46; }
  .file { border-color: #3c4b55; }
}
</style>"""
