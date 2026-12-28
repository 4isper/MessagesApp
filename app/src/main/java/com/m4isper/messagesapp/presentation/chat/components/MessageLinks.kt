package com.m4isper.messagesapp.presentation.chat.components

import android.text.SpannableString
import android.text.style.URLSpan
import android.text.util.Linkify
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration

/** Ссылка в тексте сообщения: диапазон символов и адрес для открытия. */
data class MessageLink(
    val start: Int,
    val end: Int,
    val url: String,
)

/** Размеченный текст сообщения: подчёркнутые ссылки и их диапазоны для тапа. */
data class LinkifiedMessage(
    val text: AnnotatedString,
    val links: List<MessageLink>,
)

/**
 * Делает в тексте сообщения ссылки, почту и телефоны заметными: разметка
 * та же, что у системного Linkify, но без встроенного обработчика Compose,
 * который срабатывает даже после долгого нажатия. Тап по ссылке ищет
 * [MessageLink] через [linkAtTap] и открывает адрес, а долгое нажатие
 * всегда остаётся меню сообщения.
 */
fun linkifyMessage(
    text: String,
    linkColor: Color,
    highlightQuery: String = "",
    highlightColor: Color = Color.Unspecified,
): LinkifiedMessage {
    val spannable =
        SpannableString(text).also { spannable ->
            Linkify.addLinks(spannable, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES or Linkify.PHONE_NUMBERS)
        }
    val spans =
        spannable
            .getSpans(0, spannable.length, URLSpan::class.java)
            .sortedBy { spannable.getSpanStart(it) }
    val linked = spannable.toString()
    val links = mutableListOf<MessageLink>()
    val base =
        buildAnnotatedString {
            var cursor = 0
            for (span in spans) {
                val start = spannable.getSpanStart(span).coerceIn(0, linked.length)
                val end = spannable.getSpanEnd(span).coerceIn(0, linked.length)
                if (start < cursor || end <= start) continue
                append(linked.substring(cursor, start))
                pushStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                append(linked.substring(start, end))
                pop()
                links += MessageLink(start = start, end = end, url = span.url)
                cursor = end
            }
            append(linked.substring(cursor))
        }
    val needle = highlightQuery.trim()
    val ranges = if (needle.isEmpty()) emptyList() else matchRanges(linked, needle)
    if (ranges.isEmpty() || highlightColor == Color.Unspecified) return LinkifiedMessage(text = base, links = links)
    val highlighted =
        buildAnnotatedString {
            append(base)
            ranges.forEach { range ->
                addStyle(SpanStyle(background = highlightColor), range.first, range.last + 1)
            }
        }
    return LinkifiedMessage(text = highlighted, links = links)
}

/** Диапазоны вхождений запроса без учёта регистра: для подсветки поиска в пузыре. */
internal fun matchRanges(
    text: String,
    needle: String,
): List<IntRange> {
    if (needle.isEmpty()) return emptyList()
    val result = mutableListOf<IntRange>()
    var from = 0
    while (from <= text.length - needle.length) {
        val index = text.indexOf(needle, from, ignoreCase = true)
        if (index < 0) break
        result += index until index + needle.length
        from = index + needle.length
    }
    return result
}

/** Ссылка под точкой тапа внутри текста; `null`, если попали в обычное слово. */
fun linkAtTap(
    links: List<MessageLink>,
    layout: TextLayoutResult?,
    position: Offset,
): MessageLink? {
    if (layout == null || links.isEmpty()) return null
    val offset = layout.getOffsetForPosition(position)
    return links.firstOrNull { link -> offset in link.start until link.end }
}
