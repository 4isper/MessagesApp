package com.m4isper.messagesapp.domain.model

enum class MessageDirection {
    INCOMING,
    OUTGOING,
}

enum class MessageStatus {
    /** Входящее, уже полученное устройством. */
    RECEIVED,

    /** Черновик, ещё не отправленный. */
    DRAFT,

    /** Исходящее в процессе отправки. */
    SENDING,

    /** Исходящее отправлено. */
    SENT,

    /** Отправка не удалась. */
    FAILED,
}

/** Отчёт о доставке исходящего сообщения: приходит отдельно от статуса отправки. */
enum class DeliveryState {
    DELIVERED,
    FAILED,

    /** MMS прочитана получателем (отчёт о прочтении). */
    READ,
}

/** Одно сообщение в переписке: SMS или MMS. */
data class Message(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val direction: MessageDirection,
    val status: MessageStatus,
    val isRead: Boolean,
    val isMms: Boolean = false,
    val subscriptionId: Int? = null,
    /** Имя отправителя входящего из контактов (или его номер); у исходящих пусто. */
    val senderLabel: String = "",
    /** Известный отчёт о доставке; `null`, пока отчёт не пришёл или не запрашивался. */
    val delivery: DeliveryState? = null,
    /** Вложения MMS, уже сохранённые в провайдере устройства. */
    val attachments: List<MmsAttachment> = emptyList(),
    /** Слайды входящей MMS, разобранные из SMIL: порядок, подписи и длительности. */
    val slides: List<MmsSlide> = emptyList(),
) {
    /** Ключ для списка: id SMS и MMS живут в разных таблицах провайдера. */
    val stableKey: String
        get() = "${if (isMms) "mms" else "sms"}-$id"

    val isOutgoing: Boolean
        get() = direction == MessageDirection.OUTGOING
}
