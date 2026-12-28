package com.m4isper.messagesapp.domain.conversations

/**
 * Сравнение телефонных номеров по цифрам: пробелы, дефисы и скобки не мешают
 * узнать один и тот же номер. Для длинных номеров (от 10 цифр) сравниваются
 * последние 10 цифр, поэтому +7 999 000-00-01 и 8 999 000 00 01 — один номер.
 */
fun sameAddress(
    first: String,
    second: String,
): Boolean {
    val firstDigits = digitsOf(first)
    val secondDigits = digitsOf(second)
    return when {
        firstDigits.isEmpty() || secondDigits.isEmpty() -> false
        firstDigits == secondDigits -> true
        else ->
            firstDigits.length >= NATIONAL_DIGITS &&
                secondDigits.length >= NATIONAL_DIGITS &&
                firstDigits.takeLast(NATIONAL_DIGITS) == secondDigits.takeLast(NATIONAL_DIGITS)
    }
}

private fun digitsOf(address: String): String = address.filter { it.isDigit() }

private const val NATIONAL_DIGITS = 10
