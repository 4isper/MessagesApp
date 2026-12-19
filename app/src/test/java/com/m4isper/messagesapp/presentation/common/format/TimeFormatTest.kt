package com.m4isper.messagesapp.presentation.common.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class TimeFormatTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val locale = Locale.forLanguageTag("ru-RU")
    private val today = LocalDate.of(2026, 12, 19)
    private val nowMillis =
        today
            .atTime(15, 30)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    private fun millisOf(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Long =
        LocalDate
            .of(year, month, day)
            .atTime(hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `today shows hours and minutes`() {
        val result =
            formatConversationTime(
                timestampMillis = millisOf(2026, 12, 19, 9, 5),
                nowMillis = nowMillis,
                zone = zone,
                locale = locale,
                todayLabel = "Сегодня",
                yesterdayLabel = "Вчера",
            )
        assertEquals("09:05", result)
    }

    @Test
    fun `yesterday shows the yesterday label`() {
        val result =
            formatConversationTime(
                timestampMillis = millisOf(2026, 12, 18, 23, 59),
                nowMillis = nowMillis,
                zone = zone,
                locale = locale,
                todayLabel = "Сегодня",
                yesterdayLabel = "Вчера",
            )
        assertEquals("Вчера", result)
    }

    @Test
    fun `same year shows day and short month`() {
        val result =
            formatConversationTime(
                timestampMillis = millisOf(2026, 12, 5, 12, 0),
                nowMillis = nowMillis,
                zone = zone,
                locale = locale,
                todayLabel = "Сегодня",
                yesterdayLabel = "Вчера",
            )
        assertEquals("5 дек.", result)
    }

    @Test
    fun `previous year shows numeric date`() {
        val result =
            formatConversationTime(
                timestampMillis = millisOf(2025, 12, 31, 12, 0),
                nowMillis = nowMillis,
                zone = zone,
                locale = locale,
                todayLabel = "Сегодня",
                yesterdayLabel = "Вчера",
            )
        assertEquals("31.12.25", result)
    }

    @Test
    fun `day header uses today and yesterday labels`() {
        assertEquals(
            "Сегодня",
            formatChatDayHeader(today, today, locale, todayLabel = "Сегодня", yesterdayLabel = "Вчера"),
        )
        assertEquals(
            "Вчера",
            formatChatDayHeader(today.minusDays(1), today, locale, todayLabel = "Сегодня", yesterdayLabel = "Вчера"),
        )
    }

    @Test
    fun `day header includes the year only for another year`() {
        assertEquals(
            "5 декабря",
            formatChatDayHeader(LocalDate.of(2026, 12, 5), today, locale, "Сегодня", "Вчера"),
        )
        assertEquals(
            "5 декабря 2025",
            formatChatDayHeader(LocalDate.of(2025, 12, 5), today, locale, "Сегодня", "Вчера"),
        )
    }

    @Test
    fun `message time is hours and minutes`() {
        assertEquals("07:45", formatMessageTime(millisOf(2026, 12, 19, 7, 45), zone, locale))
    }
}
