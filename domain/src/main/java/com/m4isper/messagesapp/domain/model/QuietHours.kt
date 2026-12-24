package com.m4isper.messagesapp.domain.model

import java.time.Instant
import java.time.ZoneId

/** Тихие часы: окно суток, когда входящие уведомления не звенят и не вибрируют. */
object QuietHours {
    const val DEFAULT_START_MINUTES = 22 * 60
    const val DEFAULT_END_MINUTES = 8 * 60
    const val MINUTES_PER_HOUR = 60
    const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

    /** Приводит минуты от полуночи к допустимому диапазону 0..1439. */
    fun normalizeMinutes(minutes: Int): Int = minutes.coerceIn(0, MINUTES_PER_DAY - 1)

    /** Окно в минутах от полуночи; [startMinutes] == [endMinutes] — пустое окно. */
    fun isQuiet(
        nowMillis: Long,
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        zone: ZoneId,
    ): Boolean {
        val start = normalizeMinutes(startMinutes)
        val end = normalizeMinutes(endMinutes)
        val time = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalTime()
        val minute = time.hour * MINUTES_PER_HOUR + time.minute
        val inWindow =
            when {
                start == end -> false
                start < end -> minute in start until end
                else -> minute >= start || minute < end
            }
        return enabled && inWindow
    }
}

/** Активны ли тихие часы из этих настроек в момент [nowMillis] в поясе [zone]. */
fun AppSettings.isQuietAt(
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean =
    QuietHours.isQuiet(
        nowMillis = nowMillis,
        enabled = quietHoursEnabled,
        startMinutes = quietHoursStartMinutes,
        endMinutes = quietHoursEndMinutes,
        zone = zone,
    )
