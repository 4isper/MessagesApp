package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.BackupMessage

/**
 * Собирает XML в формате SMS Backup & Restore: `<sms ... />` для SMS и
 * `<mms>` с `<parts>`/`<addr>` для MMS; вложения кодируются в base64.
 * Файл пользователь сохраняет сам через системный диалог, сеть не используется.
 */
fun buildBackupXml(
    messages: List<BackupMessage>,
    exportedAtMillis: Long,
): String =
    buildString {
        append("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>\n")
        append("<smses count=\"")
            .append(messages.size)
            .append("\" backup_set=\"MessagesApp\" backup_date=\"")
            .append(exportedAtMillis)
            .append("\">\n")
        messages.forEach { message ->
            if (message.isMms) appendMms(message) else appendSms(message)
            append('\n')
        }
        append("</smses>\n")
    }

private fun StringBuilder.appendSms(message: BackupMessage) {
    append("<sms protocol=\"0\" address=\"")
        .append(escapeXmlAttribute(message.address))
        .append("\" date=\"")
        .append(message.timestampMillis)
        .append("\" type=\"")
        .append(if (message.outgoing) SMS_TYPE_SENT else SMS_TYPE_INBOX)
        .append("\" subject=\"null\" body=\"")
        .append(escapeXmlAttribute(message.body))
        .append("\" toa=\"null\" sc_toa=\"null\" service_center=\"null\" read=\"")
        .append(if (message.read) 1 else 0)
        .append("\" status=\"-1\" locked=\"0\" date_sent=\"0\" sub_id=\"-1\" />")
}

private fun StringBuilder.appendMms(message: BackupMessage) {
    append("<mms date=\"")
        .append(message.timestampMillis)
        .append("\" msg_box=\"")
        .append(if (message.outgoing) SMS_TYPE_SENT else SMS_TYPE_INBOX)
        .append("\" read=\"")
        .append(if (message.read) 1 else 0)
        .append("\" address=\"")
        .append(escapeXmlAttribute(message.address))
        .append("\" sub_id=\"-1\">\n")
    append("<parts>\n")
    if (message.body.isNotEmpty()) {
        append("<part seq=\"-1\" ct=\"text/plain\" ")
            .append("name=\"null\" chset=\"null\" cd=\"null\" fn=\"null\" cid=\"null\" cl=\"null\" ")
            .append("ctt_s=\"null\" ctt_t=\"null\" text=\"")
            .append(escapeXmlAttribute(message.body))
            .append("\" />\n")
    }
    message.attachments.forEachIndexed { index, attachment ->
        val name = attachment.fileName.ifBlank { "attachment_$index" }
        append("<part seq=\"")
            .append(index)
            .append("\" ct=\"")
            .append(escapeXmlAttribute(attachment.contentType))
            .append("\" name=\"")
            .append(escapeXmlAttribute(name))
            .append("\" chset=\"null\" cd=\"null\" fn=\"")
            .append(escapeXmlAttribute(name))
            .append("\" cid=\"null\" cl=\"null\" ctt_s=\"null\" ctt_t=\"null\"")
        attachment.dataBase64?.let { data -> append(" data=\"").append(data).append("\"") }
        append(" />\n")
    }
    append("</parts>\n")
    append("<addr address=\"")
        .append(escapeXmlAttribute(message.address))
        .append("\" type=\"")
        .append(if (message.outgoing) ADDR_TYPE_TO else ADDR_TYPE_FROM)
        .append("\" charset=\"106\" />\n")
    append("</mms>")
}

/** Экранирование значения атрибута XML с сохранением переводов строк и табуляции. */
internal fun escapeXmlAttribute(value: String): String =
    buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\n' -> append("&#10;")
                '\r' -> append("&#13;")
                '\t' -> append("&#9;")
                else -> if (ch >= ' ') append(ch)
            }
        }
    }

private const val SMS_TYPE_INBOX = 1
private const val SMS_TYPE_SENT = 2
private const val ADDR_TYPE_FROM = 137
private const val ADDR_TYPE_TO = 151
