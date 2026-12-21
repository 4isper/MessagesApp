package com.m4isper.messagesapp.domain.sms

/** Кодировка, в которой текст реально уедет оператору: GSM-7 (160/153) или UCS-2 (70/67). */
enum class SmsEncoding { GSM7, UCS2 }

/**
 * Разбиение текста на SMS-части без единого байта по сети: считает,
 * сколько частей займёт сообщение и сколько символов осталось в последней.
 */
data class SmsSegments(
    val encoding: SmsEncoding,
    val parts: Int,
    /** Сколько символов ещё влезет в последнюю часть без увеличения числа частей. */
    val remainingInLastPart: Int,
) {
    companion object {
        val EMPTY = SmsSegments(SmsEncoding.GSM7, parts = 0, remainingInLastPart = 0)
    }
}

/**
 * Считает части SMS по правилам 3GPP TS 23.038/23.040: символы вне GSM-7
 * переводят всё сообщение в UCS-2; символы расширения GSM-7 (`^{}\[]~|€` и перевод страницы)
 * занимают два septet-а, поэтому при их наличии в одну часть влезает меньше символов.
 */
fun smsSegmentsOf(text: String): SmsSegments {
    if (text.isEmpty()) return SmsSegments.EMPTY
    val septets = gsm7SeptetsOrNull(text)
    return if (septets != null) {
        segments(septets, single = GSM7_SINGLE, multi = GSM7_MULTI, SmsEncoding.GSM7)
    } else {
        segments(text.length, single = UCS2_SINGLE, multi = UCS2_MULTI, SmsEncoding.UCS2)
    }
}

private fun segments(
    units: Int,
    single: Int,
    multi: Int,
    encoding: SmsEncoding,
): SmsSegments {
    if (units <= single) return SmsSegments(encoding, parts = 1, remainingInLastPart = single - units)
    val parts = (units - 1) / multi + 1
    val usedInLast = units - (parts - 1) * multi
    return SmsSegments(encoding, parts, remainingInLastPart = multi - usedInLast)
}

private fun gsm7SeptetsOrNull(text: String): Int? {
    var total = 0
    for (ch in text) {
        total +=
            when (ch) {
                in GSM7_BASIC -> 1
                in GSM7_EXTENSION -> 2
                else -> return null
            }
    }
    return total
}

private const val GSM7_SINGLE = 160
private const val GSM7_MULTI = 153
private const val UCS2_SINGLE = 70
private const val UCS2_MULTI = 67

/** Базовый алфавит GSM-7 по умолчанию (128 символов, включая перевод строки и возврат каретки). */
internal val GSM7_BASIC: Set<Char> =
    (
        "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?¡" +
            "ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
    ).toSet()

/** Расширенные символы GSM-7: кодируются escape-последовательностью и занимают два septet-а. */
internal val GSM7_EXTENSION: Set<Char> = setOf('\u000C', '^', '{', '}', '\\', '[', '~', ']', '|', '€')
