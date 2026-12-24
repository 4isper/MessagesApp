package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.PhoneContact
import com.m4isper.messagesapp.domain.repository.ContactsRepository

/** Читает контакты с номерами из системной записной книжки для листа нового сообщения. */
class LoadPhoneContactsUseCase(
    private val repository: ContactsRepository,
) {
    suspend operator fun invoke(): List<PhoneContact> = repository.loadContacts()
}
