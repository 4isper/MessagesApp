package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.VCard
import com.m4isper.messagesapp.domain.repository.ContactCardRepository

/** Собирает выбранный пользователем контакт в vCard-вложение для MMS. */
class BuildContactVCardUseCase(
    private val cards: ContactCardRepository,
) {
    suspend operator fun invoke(contactUri: String): MmsAttachmentDraft? {
        val card = cards.load(contactUri) ?: return null
        return MmsAttachmentDraft(
            contentType = VCard.MIME_TYPE,
            fileName = VCard.fileName(card),
            data = VCard.build(card).toByteArray(Charsets.UTF_8),
        )
    }
}
