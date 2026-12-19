package com.m4isper.messagesapp.presentation.common.format

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Время в строке списка диалогов: сегодня — часы, вчера — «Вчера», дальше дата. */
fun formatConversationTime(
    timestampMillis: Long,
    nowMillis: Long,
    zone: ZoneId,
    locale: Locale,
    todayLabel: String,
    yesterdayLabel: String,
): String {
    val date = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return when {
        date == today -> formatMessageTime(timestampMillis, zone, locale)
        date == today.minusDays(1) -> yesterdayLabel
        date.year == today.year -> date.format(DateTimeFormatter.ofPattern("d MMM", locale))
        else -> date.format(DateTimeFormatter.ofPattern("dd.MM.yy", locale))
    }
}

/** Заголовок дня в переписке: «Сегодня», «Вчера» или дата. */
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
                day.format(DateTimeFormatter.ofPattern("d MMMM", locale))
            } else {
                day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale))
            }
    }

/** Время сообщения в переписке: часы и минуты. */
fun formatMessageTime(
    timestampMillis: Long,
    zone: ZoneId,
    locale: Locale,
): String =
    Instant
        .ofEpochMilli(timestampMillis)
        .atZone(zone)
        .toLocalTime()
        .format(DateTimeFormatter.ofPattern("HH:mm", locale))
