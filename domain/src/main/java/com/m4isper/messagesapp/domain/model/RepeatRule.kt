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
    SELECTED_DAYS,
    WEEKLY,
    MONTHLY,
    YEARLY,
    ;

    /**
     * Следующий момент после [sendAtMillis], который ещё не наступил ([nowMillis]).
     * Шаг считается от исходной даты, поэтому «31-е число» и 29 февраля не съезжают.
     */
    @Suppress("LongParameterList") // Осознанно: правило, дата, «сейчас», пояс и выбранные дни недели.
    fun nextSendAt(
        sendAtMillis: Long,
        nowMillis: Long,
        zone: ZoneId,
        selectedDays: Set<DayOfWeek> = emptySet(),
    ): Long {
        val base = Instant.ofEpochMilli(sendAtMillis).atZone(zone)
        val candidate =
            when (this) {
                WEEKDAYS -> nextWeekday(base, nowMillis)
                SELECTED_DAYS -> nextSelected(base, nowMillis, selectedDays.ifEmpty { WEEKDAYS_SET })
                else -> nextStep(base, nowMillis)
            }
        return candidate.toInstant().toEpochMilli()
    }

    private fun nextStep(
        base: ZonedDateTime,
        nowMillis: Long,
    ): ZonedDateTime {
        var step = 1L
        while (step < MAX_STEPS && occurrence(base, step).toInstant().toEpochMilli() <= nowMillis) step++
        return occurrence(base, step)
    }

    /** Ближайший день из [days] после [base], начиная со следующего дня, и позже [nowMillis]. */
    private fun nextSelected(
        base: ZonedDateTime,
        nowMillis: Long,
        days: Set<DayOfWeek>,
    ): ZonedDateTime {
        var candidate = base.plusDays(1)
        var guard = 0
        while ((candidate.dayOfWeek !in days || candidate.toInstant().toEpochMilli() <= nowMillis) &&
            guard < MAX_DAY_STEPS
        ) {
            candidate = candidate.plusDays(1)
            guard++
        }
        return candidate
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
            // Для WEEKDAYS и SELECTED_DAYS nextSendAt считает дни отдельно; ветки нужны для when.
            WEEKDAYS -> base.plusDays(step)
            SELECTED_DAYS -> base.plusWeeks(step)
            WEEKLY -> base.plusWeeks(step)
            MONTHLY -> base.plusMonths(step)
            YEARLY -> base.plusYears(step)
        }

    companion object {
        private const val MAX_STEPS = 100_000L
        private const val MAX_DAY_STEPS = 21_000
        private val WEEKDAYS_SET =
            setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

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
        copy(sendAtMillis = repeat.nextSendAt(sendAtMillis, nowMillis, zone, repeatDays))
    }
