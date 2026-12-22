package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsSendOutcome
import com.m4isper.messagesapp.domain.model.MmsSendRequest
import com.m4isper.messagesapp.domain.model.SendMessageResult

/** Порт отправки MMS: приложение отдаёт PDU системному MmsService, сеть открывает он. */
interface MmsSender {
    /**
     * Кладёт исходящую MMS в outbox провайдера и просит системный MmsService
     * отправить её. [threadId] равен `null` для нового диалога.
     */
    suspend fun send(
        threadId: Long?,
        address: String,
        body: String,
        attachments: List<MmsAttachmentDraft>,
        subscriptionId: Int? = null,
    ): SendMessageResult

    /** Повторяет отправку упавшей MMS из её строки провайдера, не создавая дубль. */
    suspend fun resend(
        message: Message,
        subscriptionId: Int? = null,
    ): SendMessageResult

    /** Повторная попытка после MMS_ERROR_RETRY по сохранённому PDU-файлу. */
    suspend fun dispatch(request: MmsSendRequest): Boolean

    /**
     * Итог отправки от MmsService: успех убирает нашу outbox-строку (система уже
     * сохранила Sent), повтор оставляет её до следующей попытки, провал помечает
     * Failed. [systemRowUri] — строка, которую система сохранила по PDU (extra «uri»).
     */
    suspend fun completeSend(
        request: MmsSendRequest,
        resultCode: Int,
        systemRowUri: String?,
    ): MmsSendOutcome
}
