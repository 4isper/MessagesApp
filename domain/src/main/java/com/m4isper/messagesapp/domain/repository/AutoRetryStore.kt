package com.m4isper.messagesapp.domain.repository

/**
 * Счётчик автоматических попыток отправки по ключу сообщения
 * ([com.m4isper.messagesapp.domain.model.AutoRetry.messageKey]).
 */
interface AutoRetryStore {
    fun attempts(key: String): Int

    /** Увеличивает счётчик попыток и возвращает новое значение. */
    fun recordAttempt(key: String): Int

    /** Забывает счётчик сообщения (отправлено, исчезло или попытки исчерпаны). */
    fun clear(key: String)
}
