package com.m4isper.messagesapp.domain.model

/**
 * Вложение MMS, уже сохранённое в провайдере устройства: часть мультимедиа-сообщения
 * с типом содержимого и (если есть) именем файла. Сеть для просмотра не нужна.
 */
data class MmsAttachment(
    /** `_id` строки в `content://mms/part`, по нему открывается содержимое части. */
    val partId: Long,
    val contentType: String,
    val fileName: String = "",
) {
    val isImage: Boolean
        get() = contentType.startsWith("image/")
}
