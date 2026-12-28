package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ContactCard

/** Чтение контакта из системной записной книжки по URI из системного выбора телефона. */
interface ContactCardRepository {
    suspend fun load(contactUri: String): ContactCard?
}
