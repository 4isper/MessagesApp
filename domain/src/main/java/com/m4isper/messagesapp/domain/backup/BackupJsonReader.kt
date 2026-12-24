package com.m4isper.messagesapp.domain.backup

import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ParsedBackup

/** Разбор собственного JSON-бэкапа: `{"version":1,"messages":[...]}`. */
internal fun readJsonBackup(text: String): ParsedBackup? {
    val root = JsonReader(text).parseDocument() as? JsonValue.Obj
    val items = (root?.fields?.get("messages") as? JsonValue.Arr)?.items ?: return null
    val messages = mutableListOf<BackupMessage>()
    var skipped = 0
    for (item in items) {
        val message = backupMessageOf(item)
        if (message == null) skipped++ else messages += message
    }
    val preferences = readBackupPreferences(root?.fields?.get("preferences"))
    return ParsedBackup(BackupFormat.JSON, messages, skipped, preferences = preferences)
}

/** Одно сообщение из массива `messages`; `null` — повреждённая запись. */
private fun backupMessageOf(value: JsonValue): BackupMessage? {
    val fields = (value as? JsonValue.Obj)?.fields
    val isMms = (fields?.get("mms") as? JsonValue.Bool)?.value == true
    val address = (fields?.get("address") as? JsonValue.Str)?.value?.trim().orEmpty()
    val body = (fields?.get("body") as? JsonValue.Str)?.value
    val timestamp = (fields?.get("timestampMillis") as? JsonValue.Num)?.raw?.toLongOrNull()
    val outgoing = (fields?.get("outgoing") as? JsonValue.Bool)?.value
    val read = (fields?.get("read") as? JsonValue.Bool)?.value
    val hasCore = address.isNotBlank() && body != null && timestamp != null && timestamp > 0
    val hasFlags = outgoing != null && read != null
    return if (hasCore && hasFlags) {
        BackupMessage(
            address = address,
            body = requireNotNull(body),
            timestampMillis = requireNotNull(timestamp),
            outgoing = requireNotNull(outgoing),
            read = requireNotNull(read),
            isMms = isMms,
            attachments = if (isMms) attachmentsOf(fields) else emptyList(),
        )
    } else {
        null
    }
}

/** Вложения MMS из массива `attachments`; записи без типа содержимого отбрасываются. */
private fun attachmentsOf(fields: Map<String, JsonValue>?): List<BackupAttachment> {
    val items = (fields?.get("attachments") as? JsonValue.Arr)?.items ?: return emptyList()
    val attachments = mutableListOf<BackupAttachment>()
    for (item in items) {
        val attachmentFields = (item as? JsonValue.Obj)?.fields
        val contentType = (attachmentFields?.get("contentType") as? JsonValue.Str)?.value?.trim().orEmpty()
        if (contentType.isNotEmpty()) {
            attachments +=
                BackupAttachment(
                    contentType = contentType,
                    fileName = (attachmentFields?.get("name") as? JsonValue.Str)?.value.orEmpty(),
                    dataBase64 = (attachmentFields?.get("data") as? JsonValue.Str)?.value,
                )
        }
    }
    return attachments
}

/** Минимальные JSON-значения: нужны только для чтения собственного экспорта. */
internal sealed interface JsonValue {
    data class Obj(
        val fields: Map<String, JsonValue>,
    ) : JsonValue

    data class Arr(
        val items: List<JsonValue>,
    ) : JsonValue

    data class Str(
        val value: String,
    ) : JsonValue

    data class Num(
        val raw: String,
    ) : JsonValue

    data class Bool(
        val value: Boolean,
    ) : JsonValue

    data object Null : JsonValue
}

/**
 * Небольшой строгий JSON-парсер без внешних зависимостей: принимает только
 * корректный документ целиком, иначе возвращает `null`.
 */
internal class JsonReader(
    private val source: String,
) {
    private var index = 0

    fun parseDocument(): JsonValue? {
        skipWhitespace()
        val value = readValue()
        skipWhitespace()
        return if (value != null && index == source.length) value else null
    }

    private fun readValue(): JsonValue? {
        skipWhitespace()
        if (index >= source.length) return null
        return when (val ch = source[index]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()?.let(JsonValue::Str)
            't' -> readLiteral("true", JsonValue.Bool(true))
            'f' -> readLiteral("false", JsonValue.Bool(false))
            'n' -> readLiteral("null", JsonValue.Null)
            else -> if (ch == '-' || ch.isDigit()) readNumber() else null
        }
    }

    private fun readObject(): JsonValue.Obj? {
        index++
        val fields = LinkedHashMap<String, JsonValue>()
        var state = ObjectState.FIRST_OR_CLOSE
        var failed = false
        while (!failed && state != ObjectState.CLOSED) {
            skipWhitespace()
            val next = stepObject(state, fields)
            if (next == null) failed = true else state = next
        }
        return if (failed) null else JsonValue.Obj(fields)
    }

    private fun stepObject(
        state: ObjectState,
        fields: MutableMap<String, JsonValue>,
    ): ObjectState? {
        if (state == ObjectState.FIRST_OR_CLOSE && consumeIf('}')) return ObjectState.CLOSED
        val key = readString()
        skipWhitespace()
        val value = if (key != null && consumeIf(':')) readValue() else null
        if (key != null && value != null) fields[key] = value
        skipWhitespace()
        return when {
            key == null || value == null -> null
            consumeIf(',') -> ObjectState.ENTRY
            consumeIf('}') -> ObjectState.CLOSED
            else -> null
        }
    }

    private fun readArray(): JsonValue.Arr? {
        index++
        val items = mutableListOf<JsonValue>()
        skipWhitespace()
        var closed = consumeIf(']')
        var failed = false
        while (!closed && !failed) {
            val value = readValue()
            skipWhitespace()
            when {
                value == null -> failed = true
                consumeIf(',') -> items += value
                consumeIf(']') -> {
                    items += value
                    closed = true
                }
                else -> failed = true
            }
        }
        return if (failed) null else JsonValue.Arr(items)
    }

    private fun readString(): String? {
        if (!consumeIf('"')) return null
        val sb = StringBuilder()
        var closed = false
        var failed = false
        while (!closed && !failed && index < source.length) {
            val ch = source[index++]
            when {
                ch == '"' -> closed = true
                ch == '\\' -> failed = !appendEscape(sb)
                ch.code < CONTROL_LIMIT -> failed = true
                else -> sb.append(ch)
            }
        }
        return if (closed && !failed) sb.toString() else null
    }

    private fun appendEscape(sb: StringBuilder): Boolean {
        val esc = source.getOrNull(index++) ?: return false
        val ch =
            when (esc) {
                '"', '\\', '/' -> esc
                'b' -> '\b'
                'f' -> '\u000C'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'u' -> {
                    val code = unicodeCodeAt(source, index)
                    if (code != null) index += UNICODE_DIGITS
                    code
                }
                else -> null
            }
        if (ch != null) sb.append(ch)
        return ch != null
    }

    private fun readNumber(): JsonValue.Num? {
        val start = index
        while (index < source.length && source[index].let { it.isDigit() || it in NUMBER_CHARS }) index++
        val raw = source.substring(start, index)
        return if (raw.toDoubleOrNull() != null) JsonValue.Num(raw) else null
    }

    private fun readLiteral(
        word: String,
        value: JsonValue,
    ): JsonValue? =
        if (source.startsWith(word, index)) {
            index += word.length
            value
        } else {
            null
        }

    private fun skipWhitespace() {
        while (index < source.length && source[index] in WHITESPACE) index++
    }

    private fun consumeIf(expected: Char): Boolean =
        if (index < source.length && source[index] == expected) {
            index++
            true
        } else {
            false
        }

    private enum class ObjectState { FIRST_OR_CLOSE, ENTRY, CLOSED }

    private companion object {
        const val CONTROL_LIMIT = 32
        const val UNICODE_DIGITS = 4
        const val NUMBER_CHARS = "+-.eE"
        const val WHITESPACE = " \t\r\n"
    }
}

private fun unicodeCodeAt(
    source: String,
    start: Int,
): Char? =
    if (start + HEX_DIGITS > source.length) {
        null
    } else {
        val code = source.substring(start, start + HEX_DIGITS).toIntOrNull(HEX_RADIX)
        code?.toChar()
    }

private const val HEX_DIGITS = 4
private const val HEX_RADIX = 16
