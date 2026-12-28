package com.m4isper.messagesapp.presentation.common.format

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Паттерн времени из системной настройки 12/24 часа и текущей локали:
 * `HH:mm` для 24-часового формата, `h:mm a` для английского 12-часового и
 * локализованный порядок для остальных. Держать его вне форматтеров, чтобы
 * тесты формата не зависели от Android-настроек.
 */
fun timePatternFor(
    locale: Locale,
    is24Hour: Boolean,
): String = DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm")

/** Паттерн времени текущего устройства: следует системной настройке 12/24 часа. */
@Composable
fun rememberTimePattern(): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(context, locale) { timePatternFor(locale, DateFormat.is24HourFormat(context)) }
}

/** Время в строке списка диалогов: сегодня — часы, вчера — «Вчера», дальше дата. */
fun formatConversationTime(
    timestampMillis: Long,
    nowMillis: Long,
    zone: ZoneId,
    locale: Locale,
    timePattern: String,
    todayLabel: String,
    yesterdayLabel: String,
): String {
    val date = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return when {
        date == today -> formatMessageTime(timestampMillis, zone, locale, timePattern)
        date == today.minusDays(1) -> yesterdayLabel
        date.year == today.year -> date.format(DateTimeFormatter.ofPattern("d MMM", locale))
        else -> date.format(DateTimeFormatter.ofPattern("dd.MM.yy", locale))
    }
}

/** Заголовок дня в переписке: «Сегодня», «Вчера» или дата с днём недели. */
fun formatChatDayHeader(
    day: LocalDate,
    today: LocalDate,
    locale: Locale,
    todayLabel: String,
    yesterdayLabel: String,
): String =
    when (day) {
        today -> todayLabel
        today.minusDays(1) -> yesterdayLabel
        else ->
            if (day.year == today.year) {
                day.format(DateTimeFormatter.ofPattern("EEE, d MMMM", locale))
            } else {
                day.format(DateTimeFormatter.ofPattern("EEE, d MMMM yyyy", locale))
            }
    }

/** Время сообщения в переписке: по системному паттерну (12 или 24 часа). */
fun formatMessageTime(
    timestampMillis: Long,
    zone: ZoneId,
    locale: Locale,
    timePattern: String,
): String =
    Instant
        .ofEpochMilli(timestampMillis)
        .atZone(zone)
        .toLocalTime()
        .format(DateTimeFormatter.ofPattern(timePattern, locale))

/** Дата и время сообщения для экрана «Детали»: дата полностью, время по системному паттерну. */
fun formatMessageDateTime(
    timestampMillis: Long,
    zone: ZoneId,
    locale: Locale,
    timePattern: String,
): String {
    val time = Instant.ofEpochMilli(timestampMillis).atZone(zone)
    val date = time.toLocalDate().format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
    val clock = time.toLocalTime().format(DateTimeFormatter.ofPattern(timePattern, locale))
    return "$date, $clock"
}
