package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.PhoneContact

/** Системная записная книжка: контакты с номерами телефонов для выбора получателей. */
interface ContactsRepository {
    suspend fun loadContacts(): List<PhoneContact>
}
