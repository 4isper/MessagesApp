package com.m4isper.messagesapp.domain.conversations

import com.m4isper.messagesapp.domain.model.ConversationSummary

private const val MIN_SERVICE_CODE_LENGTH = 3
private const val MAX_SERVICE_CODE_LENGTH = 6

private val TRANSACTION_KEYWORDS =
    listOf(
        "списан",
        "зачислен",
        "начислен",
        "покупк",
        "оплат",
        "платёж",
        "платеж",
        "перевод",
        "баланс",
        "снятие",
        "пополнен",
        "карт",
        "счёт",
        "счет",
        "transaction",
        "payment",
        "purchase",
        "debit",
        "credit",
        "balance",
        "transfer",
        "withdraw",
        "deposit",
        "charged",
        "refund",
    )

/**
 * Локально относит диалог к «Кодам и сервисам»: код подтверждения в последнем
 * сообщении или отправитель-сервис (короткий номер либо буквенное имя) без контакта.
 * Групповые чаты и личные номера сюда не попадают.
 */
fun isServiceConversation(conversation: ConversationSummary): Boolean {
    val participant = conversation.participants.singleOrNull()
    return extractOtpCode(conversation.snippet) != null ||
        (participant != null && participant.contactId == null && looksLikeServiceAddress(participant.address))
}

/** Короткий код (3–6 цифр) или буквенное имя отправителя; телефоны и почта — нет. */
fun looksLikeServiceAddress(address: String): Boolean {
    val trimmed = address.trim()
    val phoneOrMail = trimmed.isEmpty() || trimmed.startsWith("+") || '@' in trimmed
    val senderName = trimmed.any(Char::isLetter)
    val shortCode = trimmed.all(Char::isDigit) && trimmed.length in MIN_SERVICE_CODE_LENGTH..MAX_SERVICE_CODE_LENGTH
    return !phoneOrMail && (senderName || shortCode)
}

/**
 * Локально относит диалог к «Транзакциям» по словам о платежах и переводах
 * в последнем сообщении; база — те же короткие и русские/английские корни.
 */
fun isTransactionConversation(conversation: ConversationSummary): Boolean {
    val text = conversation.snippet.lowercase()
    return TRANSACTION_KEYWORDS.any(text::contains)
}
