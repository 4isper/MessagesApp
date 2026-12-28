package com.m4isper.messagesapp.presentation.common.format

/**
 * Номер или адрес внутри текста: изолируем LTR-метками (U+2066 … U+2069).
 * Без этого в раскладке справа налево bidi переставляет знак «+» и группы
 * цифр: «+7 999…» превращается в «…999 7+».
 */
internal fun String.ltrIsolated(): String = "\u2066$this\u2069"

/**
 * Подпись контакта или номер для показа: части, похожие на телефонные номера,
 * изолируются как LTR, имена остаются как есть.
 */
internal fun String.displayLabel(): String =
    split(", ").joinToString(", ") { part ->
        val trimmed = part.trim()
        if (trimmed.looksLikePhone()) trimmed.ltrIsolated() else trimmed
    }

private fun String.looksLikePhone(): Boolean =
    isNotEmpty() && any { it.isDigit() } && all { it.isDigit() || it in PHONE_PUNCTUATION }

private const val PHONE_PUNCTUATION = "+-() .\u00A0"
