package com.m4isper.messagesapp.domain.conversations

private val OTP_KEYWORDS =
    listOf("код", "code", "otp", "пароль", "password", "pin", "подтвержд", "verification", "verify")

private val OTP_CANDIDATE = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")

private const val OTP_KEYWORD_WINDOW = 48

/**
 * Локально вытаскивает код подтверждения из текста SMS: 4–8 цифр рядом
 * со словом «код/code/пароль/otp…». Возвращает `null`, если кода нет —
 * обычные суммы, даты и длинные числа без ключевого слова не трогаем.
 */
fun extractOtpCode(body: String): String? {
    val keywordPositions = OTP_KEYWORDS.flatMap { keyword -> occurrencesOf(body.lowercase(), keyword) }
    return keywordPositions.takeIf { it.isNotEmpty() }?.let { positions ->
        OTP_CANDIDATE
            .findAll(body)
            .map { match -> match.groupValues[1] to gapToKeywords(match.range, positions) }
            .filter { (_, gap) -> gap <= OTP_KEYWORD_WINDOW }
            .minByOrNull { (_, gap) -> gap }
            ?.first
    }
}

private fun gapToKeywords(
    range: IntRange,
    keywordPositions: List<Int>,
): Int =
    keywordPositions.minOf { keywordStart ->
        when {
            keywordStart < range.first -> range.first - keywordStart
            keywordStart > range.last -> keywordStart - range.last
            else -> 0
        }
    }

private fun occurrencesOf(
    text: String,
    keyword: String,
): List<Int> {
    val result = mutableListOf<Int>()
    var from = 0
    while (true) {
        val index = text.indexOf(keyword, from)
        if (index < 0) break
        result += index
        from = index + keyword.length.coerceAtLeast(1)
    }
    return result
}
