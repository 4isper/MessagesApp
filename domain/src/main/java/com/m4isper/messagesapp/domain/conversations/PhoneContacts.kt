package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.PhoneContact

/** Поиск по контактам: имя без учёта регистра или цифры номера без форматирования. */
fun filterPhoneContacts(
    contacts: List<PhoneContact>,
    query: String,
): List<PhoneContact> {
    val text = query.trim()
    if (text.isEmpty()) return contacts
    val digits = text.filter(Char::isDigit)
    return contacts.filter { contact ->
        contact.displayName.contains(text, ignoreCase = true) ||
            (digits.isNotEmpty() && contact.phoneNumber.filter(Char::isDigit).contains(digits))
    }
}
