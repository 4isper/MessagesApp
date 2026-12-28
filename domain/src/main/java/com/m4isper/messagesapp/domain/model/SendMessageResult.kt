package com.m4isper.messagesapp.domain.model

/** Почему сообщение не удалось даже поставить в очередь отправки. */
enum class SendFailureReason {
    EMPTY_MESSAGE,
    NO_RECIPIENT,
    NOT_DEFAULT_SMS_APP,
    PERMISSION_DENIED,
    TOO_LARGE,
    FAILED,
}

/**
 * Итог постановки сообщения в отправку. [Queued] означает, что сообщение
 * записано в провайдер как исходящее и передано SmsManager; доставку
 * подтверждает уже приёмник результата отправки.
 */
sealed interface SendMessageResult {
    /** [threadId] — диалог, в который легло сообщение; для нового номера провайдер создаёт его сам. */
    data class Queued(
        val threadId: Long,
    ) : SendMessageResult

    data class Rejected(
        val reason: SendFailureReason,
    ) : SendMessageResult
}
