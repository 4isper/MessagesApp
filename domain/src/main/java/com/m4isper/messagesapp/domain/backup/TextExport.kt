package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.BackupMessage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Подписи и локаль текстового экспорта: строки приходят из UI, сам формат — чистый JVM. */
data class TextExportOptions(
    val header: String,
    val exportedAtLabel: String,
    val outgoingLabel: String,
    val attachmentLabel: String,
    val fallbackTitle: String,
    val noMessagesLabel: String,
    val locale: Locale,
    val zone: ZoneId,
    val timePattern: String,
)

/** Один чат в текстовом экспорте: заголовок, признак группы и сообщения. */
data class TextExportChat(
    val title: String,
    val isGroup: Boolean,
    val messages: List<BackupMessage>,
)

/**
 * Собирает читаемый текстовый экспорт: шапка с датой выгрузки, затем блоки чатов
 * `=== Название ===` с разделителями дней и строками `[время] Отправитель: текст`.
 * Вложения идут отдельными строками `[Вложение: имя]`, переносы текста сохраняются.
 */
fun buildTextExport(
    chats: List<TextExportChat>,
    exportedAtMillis: Long,
    options: TextExportOptions,
): String {
    val dateFormatter = DateTimeFormatter.ofPattern(DATE_PATTERN, options.locale)
    val timeFormatter = DateTimeFormatter.ofPattern(options.timePattern, options.locale)
    return buildString {
        append(options.header).append('\n')
        append(options.exportedAtLabel).append(": ").append(formatExportedAt(exportedAtMillis, options)).append('\n')
        chats.forEach { chat -> appendChat(chat, dateFormatter, timeFormatter, options) }
    }
}

private fun StringBuilder.appendChat(
    chat: TextExportChat,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter,
    options: TextExportOptions,
) {
    val title = chat.title.ifBlank { options.fallbackTitle }
    append("\n=== ").append(title).append(" ===\n")
    if (chat.messages.isEmpty()) {
        append(options.noMessagesLabel).append('\n')
        return
    }
    appendMessages(chat, title, dateFormatter, timeFormatter, options)
}

private fun StringBuilder.appendMessages(
    chat: TextExportChat,
    title: String,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter,
    options: TextExportOptions,
) {
    var lastDate: LocalDate? = null
    chat.messages.sortedBy { it.timestampMillis }.forEach { message ->
        val dateTime = Instant.ofEpochMilli(message.timestampMillis).atZone(options.zone)
        val day = dateTime.toLocalDate()
        if (day != lastDate) {
            append('\n').append(day.format(dateFormatter)).append('\n')
            lastDate = day
        }
        append(formatMessageLine(message, chat, title, dateTime.toLocalTime().format(timeFormatter), options))
        append('\n')
    }
}

private fun formatMessageLine(
    message: BackupMessage,
    chat: TextExportChat,
    title: String,
    time: String,
    options: TextExportOptions,
): String =
    buildString {
        append('[').append(time).append("] ").append(senderOf(message, chat, title, options.outgoingLabel))
        val body = message.body.trim()
        if (body.isNotEmpty()) append(": ").append(body)
        message.attachments.forEach { attachment ->
            val name = attachment.fileName.ifBlank { attachment.contentType }
            append('\n')
                .append("  [")
                .append(options.attachmentLabel)
                .append(' ')
                .append(name)
                .append(']')
        }
    }

private fun senderOf(
    message: BackupMessage,
    chat: TextExportChat,
    title: String,
    outgoingLabel: String,
): String =
    when {
        message.outgoing -> outgoingLabel
        chat.isGroup -> message.address.ifBlank { title }
        else -> title
    }

private fun formatExportedAt(
    millis: Long,
    options: TextExportOptions,
): String {
    val dateTime = Instant.ofEpochMilli(millis).atZone(options.zone)
    val date = dateTime.toLocalDate().format(DateTimeFormatter.ofPattern(DATE_PATTERN, options.locale))
    val clock = dateTime.toLocalTime().format(DateTimeFormatter.ofPattern(options.timePattern, options.locale))
    return "$date, $clock"
}

private const val DATE_PATTERN = "d MMMM yyyy"
