package com.m4isper.messagesapp.domain.model

/**
 * Участник диалога: номер телефона и, если он есть в записной книжке,
 * данные контакта. Контакты не копируются в приложение — имя и фото
 * подставляются из системного провайдера при чтении.
 */
data class Participant(
    val address: String,
    val contactId: Long? = null,
    val displayName: String? = null,
    val photoUri: String? = null,
) {
    /** Что показывать вместо номера: имя контакта, иначе сам номер. */
    val label: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: address
}
