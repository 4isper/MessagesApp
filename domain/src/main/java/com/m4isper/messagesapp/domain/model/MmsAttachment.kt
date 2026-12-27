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

    /** Аудиозапись или голосовая заметка: проигрывается прямо в пузыре без сети. */
    val isAudio: Boolean
        get() = contentType.startsWith("audio/") || isAudioFileName(fileName)

    /** Карточка контакта vCard: открывается в «Контактах» на предпросмотр импорта. */
    val isVCard: Boolean
        get() = VCard.looksLikeVCard(contentType, fileName)
}

/** Некоторые провайдеры отдают голосовые как application/octet-stream — смотрим на расширение. */
private fun isAudioFileName(fileName: String): Boolean =
    fileName.substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS

private val AUDIO_EXTENSIONS = setOf("m4a", "mp3", "3gp", "amr", "ogg", "wav", "aac")
