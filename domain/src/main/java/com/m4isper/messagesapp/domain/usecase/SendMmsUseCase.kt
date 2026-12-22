package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MmsSender

/** Отправка MMS с проверкой получателей, непустого содержимого и лимита размера. */
class SendMmsUseCase(
    private val sender: MmsSender,
) {
    suspend operator fun invoke(
        threadId: Long?,
        addresses: List<String>,
        body: String,
        subject: String = "",
        attachments: List<MmsAttachmentDraft> = emptyList(),
        subscriptionId: Int? = null,
    ): SendMessageResult {
        val text = body.trim()
        val title = subject.trim()
        val recipients = addresses.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return when {
            text.isEmpty() && title.isEmpty() && attachments.isEmpty() ->
                SendMessageResult.Rejected(SendFailureReason.EMPTY_MESSAGE)
            recipients.isEmpty() -> SendMessageResult.Rejected(SendFailureReason.NO_RECIPIENT)
            !MmsLimits.fits(MmsLimits.payloadBytes(text, attachments)) ->
                SendMessageResult.Rejected(SendFailureReason.TOO_LARGE)
            else ->
                sender.send(
                    threadId = threadId,
                    addresses = recipients,
                    body = text,
                    subject = title,
                    attachments = attachments,
                    subscriptionId = subscriptionId,
                )
        }
    }
}
