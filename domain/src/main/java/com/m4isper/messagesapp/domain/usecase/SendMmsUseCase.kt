package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.MessageSignature
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.SendFailureReason
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.MmsSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.first

/** Отправка MMS: получатели, содержимое, лимит размера и подпись из настроек. */
class SendMmsUseCase(
    private val sender: MmsSender,
    private val settings: SettingsStore,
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
            else -> sendSigned(threadId, recipients, text, title, attachments, subscriptionId)
        }
    }

    private suspend fun sendSigned(
        threadId: Long?,
        recipients: List<String>,
        text: String,
        title: String,
        attachments: List<MmsAttachmentDraft>,
        subscriptionId: Int?,
    ): SendMessageResult {
        val current = settings.observeSettings().first()
        val signed =
            if (current.signatureEnabled) {
                MessageSignature.apply(text, current.signatureText)
            } else {
                text
            }
        if (!MmsLimits.fits(MmsLimits.payloadBytes(signed, attachments))) {
            return SendMessageResult.Rejected(SendFailureReason.TOO_LARGE)
        }
        return sender.send(
            threadId = threadId,
            addresses = recipients,
            body = signed,
            subject = title,
            attachments = attachments,
            subscriptionId = subscriptionId,
        )
    }
}
