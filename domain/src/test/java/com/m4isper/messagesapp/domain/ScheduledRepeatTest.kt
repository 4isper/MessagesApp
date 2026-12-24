package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.nextOccurrence
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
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
    fun `unknown stored rule falls back to none`() {
        assertEquals(RepeatRule.NONE, RepeatRule.fromName(null))
        assertEquals(RepeatRule.NONE, RepeatRule.fromName("HOURLY"))
        assertEquals(RepeatRule.YEARLY, RepeatRule.fromName("YEARLY"))
    }
}
