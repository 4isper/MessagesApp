package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.nextOccurrence
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduledRepeatTest {
    private val zone = ZoneId.of("Europe/Moscow")

    private fun millis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 9,
        minute: Int = 0,
    ): Long = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun message(
        at: Long,
        rule: RepeatRule,
    ) = ScheduledMessage("id", "+79990001122", "Поздравляю", at, repeat = rule)

    @Test
    fun `daily weekly and yearly advance from the original moment`() {
        val at = millis(2026, 12, 24)
        val now = at + 1_000L
        assertEquals(millis(2026, 12, 25), RepeatRule.DAILY.nextSendAt(at, now, zone))
        assertEquals(millis(2026, 12, 31), RepeatRule.WEEKLY.nextSendAt(at, now, zone))
        assertEquals(millis(2027, 12, 24), RepeatRule.YEARLY.nextSendAt(at, now, zone))
        assertEquals(millis(2026, 12, 25), message(at, RepeatRule.DAILY).nextOccurrence(now, zone)?.sendAtMillis)
        assertNull(message(at, RepeatRule.NONE).nextOccurrence(now, zone))
    }

    @Test
    fun `monthly keeps the original day and skips missed occurrences`() {
        val jan31 = millis(2026, 1, 31)
        assertEquals(millis(2026, 2, 28), RepeatRule.MONTHLY.nextSendAt(jan31, jan31 + 1_000L, zone))
        val afterMarch = millis(2026, 3, 31) + 1_000L
        assertEquals(millis(2026, 4, 30), RepeatRule.MONTHLY.nextSendAt(jan31, afterMarch, zone))
        val leap = millis(2028, 2, 29)
        assertEquals(millis(2029, 2, 28), RepeatRule.YEARLY.nextSendAt(leap, leap + 1_000L, zone))
        val farFuture = millis(2026, 4, 1)
        assertEquals(millis(2026, 4, 2), RepeatRule.DAILY.nextSendAt(millis(2026, 3, 31), farFuture, zone))
    }

    @Test
    fun `weekdays skip weekends and start on the next weekday after the base`() {
        val friday = millis(2026, 12, 25)
        assertEquals(millis(2026, 12, 28), RepeatRule.WEEKDAYS.nextSendAt(friday, friday + 1_000L, zone))
        val saturday = millis(2026, 12, 26, hour = 10)
        assertEquals(millis(2026, 12, 28, hour = 10), RepeatRule.WEEKDAYS.nextSendAt(saturday, saturday + 1_000L, zone))
        val mondayMorning = millis(2026, 12, 28, hour = 8)
        assertEquals(millis(2026, 12, 28), RepeatRule.WEEKDAYS.nextSendAt(friday, mondayMorning, zone))
        val tuesdayLater = millis(2027, 1, 5, hour = 10)
        assertEquals(millis(2027, 1, 6), RepeatRule.WEEKDAYS.nextSendAt(friday, tuesdayLater, zone))
        assertEquals(
            millis(2026, 12, 28),
            message(friday, RepeatRule.WEEKDAYS).nextOccurrence(friday + 1_000L, zone)?.sendAtMillis,
        )
    }

    @Test
    fun `selected days repeat only on chosen weekdays`() {
        val thursday = millis(2026, 12, 24, hour = 10)
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        assertEquals(
            millis(2026, 12, 25, hour = 10),
            RepeatRule.SELECTED_DAYS.nextSendAt(thursday, thursday + 1_000L, zone, days),
        )
        assertEquals(
            millis(2026, 12, 28, hour = 10),
            RepeatRule.SELECTED_DAYS.nextSendAt(thursday, millis(2026, 12, 25, hour = 11), zone, days),
        )
        val friday = millis(2026, 12, 25, hour = 10)
        assertEquals(
            millis(2026, 12, 28, hour = 10),
            RepeatRule.SELECTED_DAYS.nextSendAt(friday, friday + 1_000L, zone, days),
        )
        val message =
            ScheduledMessage(
                "id",
                "+79990001122",
                "Текст",
                friday,
                repeat = RepeatRule.SELECTED_DAYS,
                repeatDays = days,
            )
        assertEquals(
            millis(2026, 12, 28, hour = 10),
            message.nextOccurrence(friday + 1_000L, zone)?.sendAtMillis,
        )
        assertEquals(
            millis(2026, 12, 28, hour = 10),
            RepeatRule.SELECTED_DAYS.nextSendAt(friday, friday + 1_000L, zone, emptySet()),
        )
        assertEquals(RepeatRule.SELECTED_DAYS, RepeatRule.fromName("SELECTED_DAYS"))
    }

    @Test
    fun `unknown stored rule falls back to none`() {
        assertEquals(RepeatRule.NONE, RepeatRule.fromName(null))
        assertEquals(RepeatRule.NONE, RepeatRule.fromName("HOURLY"))
        assertEquals(RepeatRule.YEARLY, RepeatRule.fromName("YEARLY"))
        assertEquals(RepeatRule.WEEKDAYS, RepeatRule.fromName("WEEKDAYS"))
    }
}
