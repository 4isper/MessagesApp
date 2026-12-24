package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.model.isQuietAt
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class QuietHoursTest {
    private val zone = ZoneId.of("Europe/Moscow")

    private fun at(
        hour: Int,
        minute: Int,
    ): Long =
        Instant
            .parse("2026-12-24T00:00:00Z")
            .atZone(zone)
            .withHour(hour)
            .withMinute(minute)
            .toInstant()
            .toEpochMilli()

    private fun settings(
        enabled: Boolean = true,
        start: Int = QuietHours.DEFAULT_START_MINUTES,
        end: Int = QuietHours.DEFAULT_END_MINUTES,
    ) = AppSettings(quietHoursEnabled = enabled, quietHoursStartMinutes = start, quietHoursEndMinutes = end)

    @Test
    fun `overnight quiet hours cover the night and release at the end`() {
        val values = settings()
        assertTrue(values.isQuietAt(at(22, 0), zone))
        assertTrue(values.isQuietAt(at(23, 30), zone))
        assertTrue(values.isQuietAt(at(7, 59), zone))
        assertFalse(values.isQuietAt(at(8, 0), zone))
        assertFalse(values.isQuietAt(at(12, 0), zone))
        assertFalse(values.isQuietAt(at(21, 59), zone))
    }

    @Test
    fun `same-day quiet hours are a simple range`() {
        val values = settings(start = 13 * 60, end = 15 * 60)
        assertFalse(values.isQuietAt(at(12, 59), zone))
        assertTrue(values.isQuietAt(at(13, 0), zone))
        assertTrue(values.isQuietAt(at(14, 59), zone))
        assertFalse(values.isQuietAt(at(15, 0), zone))
    }

    @Test
    fun `disabled or empty window never mutes and the clock uses the passed zone`() {
        assertFalse(settings(enabled = false).isQuietAt(at(23, 0), zone))
        assertFalse(settings(start = 60, end = 60).isQuietAt(at(1, 0), zone))
        val instant = at(23, 30)
        assertFalse(settings().isQuietAt(instant, ZoneId.of("UTC")))
    }

    @Test
    fun `minutes normalize into a day and the default is disabled`() {
        assertEquals(0, QuietHours.normalizeMinutes(-5))
        assertEquals(1439, QuietHours.normalizeMinutes(1440))
        assertEquals(480, QuietHours.normalizeMinutes(QuietHours.DEFAULT_END_MINUTES))
        assertEquals(22 * 60, QuietHours.DEFAULT_START_MINUTES)
        assertEquals(8 * 60, QuietHours.DEFAULT_END_MINUTES)
        assertFalse(AppSettings().quietHoursEnabled)
    }
}
