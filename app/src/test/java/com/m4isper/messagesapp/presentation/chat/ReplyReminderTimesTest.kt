package com.m4isper.messagesapp.presentation.chat

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReplyReminderTimesTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val now = ZonedDateTime.of(2026, 12, 24, 14, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `fixed choices add the expected delay`() {
        assertEquals(now + 3_600_000L, ReplyReminderChoice.HOUR.untilMillis(now, zone))
        assertEquals(now + 3 * 3_600_000L, ReplyReminderChoice.THREE_HOURS.untilMillis(now, zone))
    }

    @Test
    fun `tomorrow morning is ten local time on the next day`() {
        val expected = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, ReplyReminderChoice.TOMORROW_MORNING.untilMillis(now, zone))
    }
}
