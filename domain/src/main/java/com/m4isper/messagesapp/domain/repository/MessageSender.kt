package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendMessageResult

/** Порт отправки SMS: домен не знает ни про SmsManager, ни про провайдер. */
interface MessageSender {
    /**
     * Ставит сообщение в очередь отправки. [threadId] равен `null` для нового
     * диалога: тогда ветку создаёт провайдер по номеру получателя.
     * [subscriptionId] — выбранная SIM, `null` — SIM по умолчанию.
     */
    suspend fun send(
        threadId: Long?,
        address: String,
        body: String,
        subscriptionId: Int? = null,
    ): SendMessageResult

    /** Повторяет отправку ранее неотправленного сообщения, не создавая дубль в переписке. */
    suspend fun resend(
        message: Message,
        subscriptionId: Int? = null,
    ): SendMessageResult
}
