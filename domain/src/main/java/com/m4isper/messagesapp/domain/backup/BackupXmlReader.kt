package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ParsedBackup

/**
 * Разбор XML SMS Backup & Restore: импортируются только `<sms ... />`
 * (входящие и исходящие), `<mms>` учитываются как пропущенные.
 * Разбор без DTD и внешних сущностей: только теги и атрибуты.
 */
internal fun readSmsBackupXml(text: String): ParsedBackup? {
    if (!text.contains("<smses")) return null
    val messages = mutableListOf<BackupMessage>()
    var skipped = tagBodies(text, "<mms").size
    for (rawAttributes in tagBodies(text, "<sms")) {
        val message = smsFromAttributes(parseAttributes(rawAttributes))
        if (message == null) skipped++ else messages += message
    }
    return ParsedBackup(BackupFormat.SMS_BACKUP_XML, messages, skipped)
}

/** Тела открывающих тегов с точным именем (`<sms`, а не `<smses`): текст между именем и `>`. */
private fun tagBodies(
    text: String,
    name: String,
): List<String> {
    val bodies = mutableListOf<String>()
    var cursor = 0
    while (cursor < text.length) {
        val start = text.indexOf(name, cursor)
        if (start < 0) {
            cursor = text.length
        } else if (!isTagBoundary(text.getOrNull(start + name.length))) {
            cursor = start + name.length
        } else {
            val end = tagEnd(text, start + name.length)
            if (end < 0) {
                cursor = text.length
            } else {
                bodies += text.substring(start + name.length, end)
                cursor = end + 1
            }
        }
    }
    return bodies
}

private fun isTagBoundary(ch: Char?): Boolean = ch != null && (ch.isWhitespace() || ch == '>' || ch == '/')

/** Индекс закрывающей `>` тега с учётом кавычек в значениях атрибутов; -1, если тег не закрыт. */
private fun tagEnd(
    text: String,
    from: Int,
): Int {
    var quote: Char? = null
    var result = -1
    var index = from
    while (result < 0 && index < text.length) {
        val ch = text[index]
        if (quote != null) {
            if (ch == quote) quote = null
        } else if (ch == '"' || ch == '\'') {
            quote = ch
        } else if (ch == '>') {
            result = index
        }
        index++
    }
    return result
}

private val ATTRIBUTE = Regex("""([A-Za-z_][A-Za-z0-9_:.\-]*)\s*=\s*(?:"([^"]*)"|'([^']*)')""")

private fun parseAttributes(raw: String): Map<String, String> =
    ATTRIBUTE
        .findAll(raw)
        .associate { match ->
            val value = match.groupValues[2].ifEmpty { match.groupValues[3] }
            match.groupValues[1] to unescapeXml(value)
        }

private fun smsFromAttributes(attrs: Map<String, String>): BackupMessage? {
    val address = attrs["address"]?.trim().orEmpty()
    val body = attrs["body"]
    val date = attrs["date"]?.toLongOrNull()
    val type = attrs["type"]?.toIntOrNull()
    val hasRecipient = address.isNotBlank() && type != null && type in SMS_TYPES
    val hasContent = body != null && date != null && date > 0
    return if (hasRecipient && hasContent) {
        BackupMessage(
            address = address,
            body = requireNotNull(body),
            timestampMillis = requireNotNull(date),
            outgoing = type == TYPE_SENT,
            read = attrs["read"] != "0",
        )
    } else {
        null
    }
}

/** Декодирует пять базовых сущностей XML и числовые ссылки `&#...;` / `&#x...;`. */
internal fun unescapeXml(value: String): String {
    if ('&' !in value) return value
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        if (ch == '&') {
            val semi = value.indexOf(';', index + 1)
            val decoded = if (semi > index) decodeEntity(value.substring(index + 1, semi)) else null
            if (decoded != null) {
                out.append(decoded)
                index = semi + 1
            } else {
                out.append(ch)
                index++
            }
        } else {
            out.append(ch)
            index++
        }
    }
    return out.toString()
}

private fun decodeEntity(entity: String): String? =
    when (entity) {
        "amp" -> "&"
        "lt" -> "<"
        "gt" -> ">"
        "quot" -> "\""
        "apos" -> "'"
        else ->
            when {
                entity.startsWith("#x") || entity.startsWith("#X") -> codePoint(entity.substring(2), HEX_RADIX)
                entity.startsWith("#") -> codePoint(entity.substring(1), DECIMAL_RADIX)
                else -> null
            }
    }

private fun codePoint(
    digits: String,
    radix: Int,
): String? {
    val code = digits.toIntOrNull(radix)
    val valid = code != null && code in 1..MAX_CODE_POINT && code !in SURROGATE_RANGE
    return if (valid) String(Character.toChars(code)) else null
}

private const val TYPE_INBOX = 1
private const val TYPE_SENT = 2
private val SMS_TYPES = setOf(TYPE_INBOX, TYPE_SENT)
private const val HEX_RADIX = 16
private const val DECIMAL_RADIX = 10
private const val MAX_CODE_POINT = 0x10FFFF
private val SURROGATE_RANGE = 0xD800..0xDFFF
