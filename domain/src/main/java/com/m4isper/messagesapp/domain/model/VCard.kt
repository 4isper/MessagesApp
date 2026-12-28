package com.m4isper.messagesapp.domain.model

/**
 * Сборка vCard 3.0 из данных контакта. Строки разделяются CRLF, значения
 * экранируются по RFC 2426, а длинные строки складываются по 75 октетов UTF-8,
 * не разрывая многобайтовые символы.
 */
object VCard {
    const val MIME_TYPE = "text/x-vcard"
    const val FILE_EXTENSION = "vcf"
    const val MAX_LINE_OCTETS = 75

    /** Типы MIME, которыми vCard приходит в MMS (в нижнем регистре). */
    val MIME_TYPES: Set<String> = setOf(MIME_TYPE, "text/vcard", "text/directory", "application/vcard")

    private const val CRLF = "\r\n"
    private const val MAX_FILE_STEM = 40
    private const val DEFAULT_FILE_STEM = "contact"

    /**
     * Похоже ли вложение на vCard: тип из [MIME_TYPES] или имя файла с расширением
     * [FILE_EXTENSION] (некоторые телефоны шлют карточку как `application/octet-stream`).
     */
    fun looksLikeVCard(
        contentType: String,
        fileName: String = "",
    ): Boolean =
        contentType.trim().lowercase() in MIME_TYPES ||
            fileName.trim().substringAfterLast('.', "").lowercase() == FILE_EXTENSION

    fun build(card: ContactCard): String {
        val displayName = displayNameOf(card)
        val lines =
            buildList {
                add("BEGIN:VCARD")
                add("VERSION:3.0")
                add("FN:${escape(displayName)}")
                if (card.familyName.isNotBlank() || card.givenName.isNotBlank()) {
                    add("N:${escape(card.familyName.trim())};${escape(card.givenName.trim())};;;")
                }
                card.phones
                    .map { phone -> ContactPhone(phone.number.trim(), phone.type.trim()) }
                    .filter { phone -> phone.number.isNotEmpty() }
                    .distinctBy { phone -> phone.number }
                    .forEach { phone -> add(phoneLine(phone)) }
                card.emails
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .distinct()
                    .forEach { email -> add("EMAIL;TYPE=INTERNET:${escape(email)}") }
                if (card.organization.isNotBlank()) add("ORG:${escape(card.organization.trim())}")
                if (card.note.isNotBlank()) add("NOTE:${escape(card.note.trim())}")
                add("END:VCARD")
            }
        return lines.joinToString(separator = CRLF, postfix = CRLF) { line -> fold(line) }
    }

    /** Экранирует обратный слэш, точку с запятой, запятую и переводы строк. */
    fun escape(value: String): String =
        buildString(value.length) {
            var index = 0
            while (index < value.length) {
                when (value[index]) {
                    '\\' -> {
                        append("\\\\")
                        index += 1
                    }
                    ';' -> {
                        append("\\;")
                        index += 1
                    }
                    ',' -> {
                        append("\\,")
                        index += 1
                    }
                    '\r' -> {
                        append("\\n")
                        index += if (index + 1 < value.length && value[index + 1] == '\n') 2 else 1
                    }
                    '\n' -> {
                        append("\\n")
                        index += 1
                    }
                    else -> {
                        append(value[index])
                        index += 1
                    }
                }
            }
        }

    /** Складывает логическую строку так, чтобы физическая строка занимала не больше 75 октетов. */
    fun fold(line: String): String {
        val out = StringBuilder(line.length + CRLF.length)
        var used = 0
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val bytes = utf8Length(codePoint)
            if (used + bytes > MAX_LINE_OCTETS) {
                out.append(CRLF).append(' ')
                used = 1
            }
            out.appendCodePoint(codePoint)
            used += bytes
            index += Character.charCount(codePoint)
        }
        return out.toString()
    }

    /** Безопасное имя файла `.vcf`: только буквы, цифры, дефис, подчёркивание и точка. */
    fun fileName(card: ContactCard): String {
        val raw = displayNameOf(card)
        val cleaned =
            buildString(raw.length) {
                var pendingSeparator = false
                raw.forEach { symbol ->
                    val plain = symbol.isLetterOrDigit() || symbol == '-' || symbol == '.'
                    if (plain || symbol == '_') {
                        append(symbol)
                        pendingSeparator = false
                    } else if (!pendingSeparator) {
                        append('_')
                        pendingSeparator = true
                    }
                }
            }.trim('_', '.')
                .take(MAX_FILE_STEM)
                .trim('_', '.')
        val stem = cleaned.ifEmpty { DEFAULT_FILE_STEM }
        return "$stem.$FILE_EXTENSION"
    }

    private fun displayNameOf(card: ContactCard): String =
        card.displayName.trim().ifEmpty {
            card.phones
                .firstOrNull { phone -> phone.number.isNotBlank() }
                ?.number
                .orEmpty()
                .trim()
        }

    private fun phoneLine(phone: ContactPhone): String {
        val type = if (phone.type.isNotEmpty()) ";TYPE=${phone.type}" else ""
        return "TEL$type:${escape(phone.number)}"
    }

    private fun utf8Length(codePoint: Int): Int =
        when {
            codePoint <= ASCII_MAX_CODE_POINT -> 1
            codePoint <= TWO_BYTE_MAX_CODE_POINT -> 2
            codePoint <= THREE_BYTE_MAX_CODE_POINT -> THREE_BYTES
            else -> FOUR_BYTES
        }

    private const val ASCII_MAX_CODE_POINT = 0x7F
    private const val TWO_BYTE_MAX_CODE_POINT = 0x7FF
    private const val THREE_BYTE_MAX_CODE_POINT = 0xFFFF
    private const val THREE_BYTES = 3
    private const val FOUR_BYTES = 4
}
