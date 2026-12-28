package com.m4isper.messagesapp.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** Тихие часы: окно суток, когда входящие уведомления не звенят и не вибрируют. */
object QuietHours {
    const val DEFAULT_START_MINUTES = 22 * 60
    const val DEFAULT_END_MINUTES = 8 * 60
    const val DEFAULT_WEEKEND_START_MINUTES = 23 * 60
    const val DEFAULT_WEEKEND_END_MINUTES = 9 * 60
    const val MINUTES_PER_HOUR = 60
    const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

    /** Приводит минуты от полуночи к допустимому диапазону 0..1439. */
    fun normalizeMinutes(minutes: Int): Int = minutes.coerceIn(0, MINUTES_PER_DAY - 1)

    /**
     * Окно в минутах от полуночи; [startMinutes] == [endMinutes] — пустое окно.
     * При [weekendEnabled] на субботе и воскресенье действует отдельное окно.
     */
    @Suppress("LongParameterList") // Осознанно: функция проверяет обычное и выходное окна тихих часов.
    fun isQuiet(
        nowMillis: Long,
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        zone: ZoneId,
        weekendEnabled: Boolean = false,
        weekendStartMinutes: Int = DEFAULT_WEEKEND_START_MINUTES,
        weekendEndMinutes: Int = DEFAULT_WEEKEND_END_MINUTES,
    ): Boolean {
        if (!enabled) return false
        val dateTime = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val weekend = dateTime.dayOfWeek == DayOfWeek.SATURDAY || dateTime.dayOfWeek == DayOfWeek.SUNDAY
        val useWeekend = weekend && weekendEnabled
        val start = normalizeMinutes(if (useWeekend) weekendStartMinutes else startMinutes)
        val end = normalizeMinutes(if (useWeekend) weekendEndMinutes else endMinutes)
        val minute = dateTime.toLocalTime().let { time -> time.hour * MINUTES_PER_HOUR + time.minute }
        val inWindow =
            when {
                start == end -> false
                start < end -> minute in start until end
                else -> minute >= start || minute < end
            }
        return inWindow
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
        weekendEnabled = quietHoursWeekendEnabled,
        weekendStartMinutes = quietHoursWeekendStartMinutes,
        weekendEndMinutes = quietHoursWeekendEndMinutes,
    )

/**
 * Тихие часы для конкретного чата: закреплённые и избранные чаты звучат,
 * когда включено исключение для важных переписок.
 */
fun AppSettings.isQuietFor(
    threadId: Long,
    flags: ConversationFlags,
    starredThreadIds: Set<Long>,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean {
    if (!isQuietAt(nowMillis, zone)) return false
    val important = flags.isPinned(threadId) || threadId in starredThreadIds
    return !(quietHoursSkipImportant && important)
}
