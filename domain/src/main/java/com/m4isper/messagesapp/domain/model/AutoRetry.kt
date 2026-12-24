package com.m4isper.messagesapp.domain.model

/**
 * Автоповтор неудачной отправки SMS/MMS: после сбоя будильник делает до трёх
 * попыток с растущими паузами (1 минута, 5 минут, 30 минут). После третьей
 * неудачной попытки автоповтор сдаётся, ручной «Повторить» остаётся доступен.
 */
object AutoRetry {
    const val MAX_ATTEMPTS = 3
    val DELAYS_MILLIS: List<Long> = listOf(60_000L, 5 * 60_000L, 30 * 60_000L)

    /** Пауза перед попыткой [attempt] (нумерация с 1); 0 — попытки исчерпаны. */
    fun delayFor(attempt: Int): Long = DELAYS_MILLIS.getOrElse(attempt - 1) { 0L }

    /** Ключ попыток в хранилище: тот же формат, что у `Message.stableKey`. */
    fun messageKey(
        messageId: Long,
        isMms: Boolean,
    ): String = "${if (isMms) "mms" else "sms"}-$messageId"
}
