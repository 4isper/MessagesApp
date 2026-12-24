package com.m4isper.messagesapp.presentation.chat

import java.time.Instant
import java.time.ZoneId

/** Варианты напоминания ответить на сообщение. */
internal enum class ReplyReminderChoice {
    HOUR,
    THREE_HOURS,
    TOMORROW_MORNING,
    ;

    fun untilMillis(
        nowMillis: Long,
        zone: ZoneId,
    ): Long =
        when (this) {
            HOUR -> nowMillis + HOUR_MS
            THREE_HOURS -> nowMillis + THREE_HOURS_MS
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
        }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val THREE_HOURS_MS = 10_800_000L
        const val TOMORROW_HOUR = 10
    }
}
