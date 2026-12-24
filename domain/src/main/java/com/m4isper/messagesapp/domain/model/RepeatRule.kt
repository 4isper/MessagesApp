package com.m4isper.messagesapp.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Как часто повторять отложенное SMS после успешной отправки. */
enum class RepeatRule {
    NONE,
    DAILY,
    WEEKDAYS,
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
        if (this == WEEKDAYS) return nextWeekday(base, nowMillis).toInstant().toEpochMilli()
        var step = 1L
        while (step < MAX_STEPS && occurrence(base, step).toInstant().toEpochMilli() <= nowMillis) step++
        return occurrence(base, step).toInstant().toEpochMilli()
    }

    /** Ближайший будний день после [base], который ещё не наступил ([nowMillis]). */
    private fun nextWeekday(
        base: ZonedDateTime,
        nowMillis: Long,
    ): ZonedDateTime {
        var candidate = base.plusDays(1)
        while (candidate.isWeekend() || candidate.toInstant().toEpochMilli() <= nowMillis) {
            candidate = candidate.plusDays(1)
        }
        return candidate
    }

    private fun ZonedDateTime.isWeekend(): Boolean = dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY

    private fun occurrence(
        base: ZonedDateTime,
        step: Long,
    ): ZonedDateTime =
        when (this) {
            NONE -> base
            DAILY -> base.plusDays(step)
            // Для WEEKDAYS nextSendAt считает будни отдельно; ветка нужна для исчерпывающего when.
            WEEKDAYS -> base.plusDays(step)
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
