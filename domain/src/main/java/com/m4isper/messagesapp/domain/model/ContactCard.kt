package com.m4isper.messagesapp.domain.model

/** Телефон контакта для vCard: номер и тип (CELL, HOME, WORK, FAX…); пустой тип не пишется. */
data class ContactPhone(
    val number: String,
    val type: String = "",
)

/** Данные контакта из системной записной книжки для отправки карточкой в MMS. */
data class ContactCard(
    val displayName: String,
    val givenName: String = "",
    val familyName: String = "",
    val phones: List<ContactPhone> = emptyList(),
    val emails: List<String> = emptyList(),
    val organization: String = "",
    val note: String = "",
)
