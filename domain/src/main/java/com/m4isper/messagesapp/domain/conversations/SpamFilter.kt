package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.SpamRules

/**
 * Решает, считать ли входящее спамом: адрес уже помечен спамом, совпала маска
 * номера, в тексте есть ключевое слово или включён фильтр неизвестных отправителей.
 */
fun isSpamMessage(
    address: String,
    body: String,
    isKnownContact: Boolean,
    rules: SpamRules,
): Boolean =
    matchesSpamPatterns(address, rules.patterns) ||
        hasSpamKeyword(body, rules.keywords) ||
        (rules.filterUnknownSenders && !isKnownContact)

fun matchesSpamPatterns(
    address: String,
    patterns: Set<String>,
): Boolean = patterns.any { pattern -> matchesSpamPattern(address, pattern) }

/**
 * Сравнивает номер с маской из цифр и `*` (любое количество цифр):
 * «900» совпадает только с 900, «+7999*» — со всеми номерами на +7999.
 * Форматирование номера (пробелы, скобки, дефисы) не важно.
 */
fun matchesSpamPattern(
    address: String,
    pattern: String,
): Boolean {
    val mask = normalizeSpamPattern(pattern)
    val digits = address.filter { it.isDigit() }
    val usable = mask != null && digits.isNotEmpty()
    return usable && Regex(maskRegex(requireNotNull(mask))).matches(digits)
}

private fun maskRegex(mask: String): String =
    buildString {
        append('^')
        for (ch in mask) {
            if (ch == '*') append("\\d*") else append(ch)
        }
        append('$')
    }

/** Оставляет в маске только цифры и `*`; без единой цифры маска считается недействительной. */
fun normalizeSpamPattern(pattern: String): String? {
    val mask = pattern.filter { it.isDigit() || it == '*' }
    return if (mask.any { it.isDigit() }) mask else null
}

fun hasSpamKeyword(
    body: String,
    keywords: Set<String>,
): Boolean =
    body.isNotBlank() &&
        keywords.any { keyword -> keyword.isNotBlank() && body.contains(keyword.trim(), ignoreCase = true) }
