package com.m4isper.messagesapp.presentation.snooze

import java.time.Instant
import java.time.ZoneId

/** Варианты отложить чат до наступления выбранного момента. */
enum class SnoozeChoice {
    HOUR,
    EIGHT_HOURS,
    TOMORROW_MORNING,
    WEEK,
    ;

    fun untilMillis(
        nowMillis: Long,
        zone: ZoneId,
    ): Long =
        when (this) {
            HOUR -> nowMillis + HOUR_MS
            EIGHT_HOURS -> nowMillis + EIGHT_HOURS_MS
            TOMORROW_MORNING -> {
                val tomorrow =
                    Instant
                        .ofEpochMilli(nowMillis)
                        .atZone(zone)
                        .toLocalDate()
                        .plusDays(1)
                tomorrow
                    .atTime(TOMORROW_HOUR, 0)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
            }
            WEEK -> nowMillis + WEEK_MS
        }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val EIGHT_HOURS_MS = 28_800_000L
        const val WEEK_MS = 604_800_000L
        const val TOMORROW_HOUR = 9
    }
}
