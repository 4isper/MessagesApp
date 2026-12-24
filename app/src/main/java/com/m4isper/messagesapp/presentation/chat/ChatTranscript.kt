package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MmsAttachment
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Тип строки печатной расшифровки чата. */
internal enum class TranscriptKind {
    TITLE,
    SUBTITLE,
    DATE,
    MESSAGE,
}

/** Готовая строка для печати: заголовок, дата или сообщение с подписью. */
internal data class TranscriptEntry(
    val kind: TranscriptKind,
    val text: String,
)

/**
 * Собирает офлайн-расшифровку переписки для печати/PDF: заголовок, дата печати,
 * разделители дней и сообщения в формате `[время] Отправитель: текст` с вложениями.
 */
@Suppress("LongParameterList") // Осознанно: форматтер получает локализацию и подписи снаружи.
internal fun buildChatTranscript(
    messages: List<Message>,
    title: String,
    printedAtLabel: String,
    zone: ZoneId,
    locale: Locale,
    timePattern: String,
    outgoingLabel: String,
    attachmentLabel: (MmsAttachment) -> String,
): List<TranscriptEntry> {
    val dateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
    val timeFormatter = DateTimeFormatter.ofPattern(timePattern, locale)
    val entries = mutableListOf<TranscriptEntry>()
    entries += TranscriptEntry(TranscriptKind.TITLE, title)
    entries += TranscriptEntry(TranscriptKind.SUBTITLE, printedAtLabel)
    var lastDate: LocalDate? = null
    messages.forEach { message ->
        val dateTime = Instant.ofEpochMilli(message.timestampMillis).atZone(zone)
        val day = dateTime.toLocalDate()
        if (day != lastDate) {
            entries += TranscriptEntry(TranscriptKind.DATE, day.format(dateFormatter))
            lastDate = day
        }
        val sender =
            if (message.isOutgoing) {
                outgoingLabel
            } else {
                message.senderLabel.ifBlank { message.address }.ifBlank { title }
            }
        val text =
            buildString {
                append('[').append(dateTime.toLocalTime().format(timeFormatter)).append("] ").append(sender)
                val body = message.body.trim()
                if (body.isNotEmpty()) append(": ").append(body)
                message.attachments.forEach { attachment ->
                    append('\n').append(attachmentLabel(attachment))
                }
            }
        entries += TranscriptEntry(TranscriptKind.MESSAGE, text)
    }
    return entries
}

/** Текстовая версия расшифровки для «Поделиться»: те же строки, дни отделены пустой строкой. */
internal fun transcriptToText(entries: List<TranscriptEntry>): String =
    buildString {
        entries.forEach { entry ->
            if (entry.kind == TranscriptKind.DATE) append('\n')
            append(entry.text).append('\n')
        }
    }.trimEnd()
