package com.m4isper.messagesapp.domain.model

/** Интервал повторного напоминания о непрочитанном диалоге, в минутах. */
object UnreadReminder {
    const val OFF = 0
    const val DEFAULT_MINUTES = 5

    /** Допустимые значения настройки: выключено или фиксированный интервал. */
    val OPTIONS: List<Int> = listOf(0, 1, 5, 15, 30)

    fun isValid(minutes: Int): Boolean = minutes in OPTIONS

    /** Неизвестное значение из старой версии или ручной правки откатывается к умолчанию. */
    fun normalize(minutes: Int): Int = minutes.takeIf(::isValid) ?: DEFAULT_MINUTES
}
