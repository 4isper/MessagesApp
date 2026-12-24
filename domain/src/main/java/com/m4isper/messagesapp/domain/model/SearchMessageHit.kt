package com.m4isper.messagesapp.domain.model

/** Найденное по тексту сообщение: куда перейти и что подсветить в выдаче. */
data class SearchMessageHit(
    val threadId: Long,
    val messageKey: String,
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val senderLabel: String = "",
    val isMms: Boolean = false,
    val isRead: Boolean = true,
    /** У MMS есть нетекстовое вложение (фото, аудио, файл). */
    val hasAttachment: Boolean = false,
    /** У MMS есть фото (часть с типом `image/…`). */
    val hasPhoto: Boolean = false,
)
