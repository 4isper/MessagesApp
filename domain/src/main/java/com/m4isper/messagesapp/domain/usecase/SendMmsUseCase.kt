package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MmsSender

/** Отправка MMS с проверкой получателя, непустого содержимого и лимита размера. */
class SendMmsUseCase(
    private val sender: MmsSender,
) {
    suspend operator fun invoke(
        threadId: Long?,
        address: String,
        body: String,
        attachments: List<MmsAttachmentDraft>,
        subscriptionId: Int? = null,
    ): SendMessageResult {
        val text = body.trim()
        return when {
            text.isEmpty() && attachments.isEmpty() -> SendMessageResult.Rejected(SendFailureReason.EMPTY_MESSAGE)
            address.isBlank() -> SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT)
            !MmsLimits.fits(MmsLimits.payloadBytes(text, attachments)) ->
                SendMessageResult.Rejected(SendFailureReason.TOO_LARGE)
            else ->
                sender.send(
                    threadId = threadId,
                    address = address.trim(),
                    body = text,
                    attachments = attachments,
                    subscriptionId = subscriptionId,
                )
        }
    }
}
