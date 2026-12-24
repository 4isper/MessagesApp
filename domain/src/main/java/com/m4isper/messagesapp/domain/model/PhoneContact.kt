package com.m4isper.messagesapp.domain.model

/** Контакт из системной записной книжки с одним номером телефона. */
data class PhoneContact(
    val contactId: Long,
    val displayName: String,
    val phoneNumber: String,
    val photoUri: String? = null,
) {
    /** Что показать, если у контакта нет имени. */
    val label: String
        get() = displayName.takeIf { it.isNotBlank() } ?: phoneNumber
}
