package com.m4isper.messagesapp.presentation.snooze

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SnoozeTimesTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val now = ZonedDateTime.of(2026, 12, 24, 14, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `fixed choices add the expected duration`() {
        assertEquals(now + 3_600_000L, SnoozeChoice.HOUR.untilMillis(now, zone))
        assertEquals(now + 8 * 3_600_000L, SnoozeChoice.EIGHT_HOURS.untilMillis(now, zone))
        assertEquals(now + 7 * 24 * 3_600_000L, SnoozeChoice.WEEK.untilMillis(now, zone))
    }

    @Test
    fun `tomorrow morning is nine local time on the next day`() {
        val expected = ZonedDateTime.of(2026, 12, 25, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, SnoozeChoice.TOMORROW_MORNING.untilMillis(now, zone))
    }
}
