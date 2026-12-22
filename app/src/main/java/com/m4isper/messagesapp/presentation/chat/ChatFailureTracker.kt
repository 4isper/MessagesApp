package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus

/**
 * Ловит асинхронный провал отправки: строка из «Отправляется» стала «Не отправлено».
 * Синхронный отказ SmsManager сюда не попадает: строку провайдера убирает
 * SmsSenderDataSource, а пользователю приходит ChatEvent.SendFailed.
 */
internal class ChatFailureTracker {
    private val seenStatuses = mutableMapOf<String, MessageStatus>()

    fun track(
        list: List<Message>,
        onFailed: (Message) -> Unit,
    ) {
        val alive = list.mapTo(mutableSetOf()) { it.stableKey }
        seenStatuses.keys.retainAll(alive)
        for (message in list) {
            if (!message.isOutgoing) {
                seenStatuses[message.stableKey] = message.status
                continue
            }
            val previous = seenStatuses.put(message.stableKey, message.status)
            if (message.status == MessageStatus.FAILED && previous == MessageStatus.SENDING) {
                onFailed(message)
            }
        }
    }
}
