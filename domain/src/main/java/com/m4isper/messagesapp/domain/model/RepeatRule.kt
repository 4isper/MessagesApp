package com.m4isper.messagesapp.domain.model

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Как часто повторять отложенное SMS после успешной отправки. */
enum class RepeatRule {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    ;

    /**
     * Следующий момент после [sendAtMillis], который ещё не наступил ([nowMillis]).
     * Шаг считается от исходной даты, поэтому «31-е число» и 29 февраля не съезжают.
     */
    fun nextSendAt(
        sendAtMillis: Long,
        nowMillis: Long,
        zone: ZoneId,
    ): Long {
        val base = Instant.ofEpochMilli(sendAtMillis).atZone(zone)
        var step = 1L
        while (step < MAX_STEPS && occurrence(base, step).toInstant().toEpochMilli() <= nowMillis) step++
        return occurrence(base, step).toInstant().toEpochMilli()
    }

    private fun occurrence(
        base: ZonedDateTime,
        step: Long,
    ): ZonedDateTime =
        when (this) {
            NONE -> base
            DAILY -> base.plusDays(step)
            WEEKLY -> base.plusWeeks(step)
            MONTHLY -> base.plusMonths(step)
            YEARLY -> base.plusYears(step)
        }

    companion object {
        private const val MAX_STEPS = 100_000L

        /** Неизвестное или отсутствующее значение — без повтора. */
        fun fromName(name: String?): RepeatRule = entries.firstOrNull { it.name == name } ?: NONE
    }
}

/** Следующая копия повторяющегося сообщения после [nowMillis]; `null` для разового. */
fun ScheduledMessage.nextOccurrence(
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): ScheduledMessage? =
    if (repeat == RepeatRule.NONE) {
        null
    } else {
        copy(sendAtMillis = repeat.nextSendAt(sendAtMillis, nowMillis, zone))
    }
