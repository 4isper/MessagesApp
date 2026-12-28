package com.m4isper.messagesapp.presentation.security

import java.time.Duration

/**
 * Неудачные попытки ввода PIN: после [DEFAULT_MAX_ATTEMPTS] ошибок ввод запирается
 * на растущую паузу (30 с, минута, две… до 15 минут). Верный PIN или биометрия
 * сбрасывают счётчик. Один экземпляр на процесс: замок один для входа в приложение,
 * закрытых чатов и их списка.
 */
class AppLockAttempts(
    private val clockNanos: () -> Long = System::nanoTime,
) {
    private var failures = 0
    private var lockedUntilNanos = 0L

    /** Сколько ещё ждать до следующей попытки; ноль — ввод открыт. */
    fun remaining(): Duration {
        val left = lockedUntilNanos - clockNanos()
        return if (left <= 0L) Duration.ZERO else Duration.ofNanos(left)
    }

    /** Неудачная попытка: счётчик растёт, после порога включается пауза. */
    fun registerFailure() {
        failures += 1
        if (failures < DEFAULT_MAX_ATTEMPTS) return
        val exponent = (failures - DEFAULT_MAX_ATTEMPTS).coerceAtMost(MAX_BACKOFF_EXPONENT)
        val delayMillis = (DEFAULT_BASE_DELAY_MILLIS shl exponent).coerceAtMost(DEFAULT_MAX_DELAY_MILLIS)
        lockedUntilNanos = clockNanos() + delayMillis * NANOS_PER_MILLI
    }

    /** Верный PIN или биометрия: счётчик и пауза сбрасываются. */
    fun registerSuccess() {
        failures = 0
        lockedUntilNanos = 0L
    }

    companion object {
        /** Сколько неудачных попыток разрешено до блокировки ввода. */
        const val DEFAULT_MAX_ATTEMPTS = 5

        /** Первая пауза после блокировки; дальше пауза удваивается. */
        const val DEFAULT_BASE_DELAY_MILLIS = 30_000L

        /** Потолок паузы между попытками. */
        const val DEFAULT_MAX_DELAY_MILLIS = 15 * 60_000L

        private const val MAX_BACKOFF_EXPONENT = 6
        private const val NANOS_PER_MILLI = 1_000_000L
    }
}

/** Сколько секунд блокировки осталось: дробные значения округляются вверх. */
internal fun lockoutSecondsLeft(remaining: Duration): Int =
    ((remaining.toMillis() + COUNTDOWN_STEP_MILLIS - 1) / COUNTDOWN_STEP_MILLIS).toInt()

/** Шаг обратного отсчёта паузы после серии неверных PIN. */
internal const val COUNTDOWN_STEP_MILLIS = 1_000L
