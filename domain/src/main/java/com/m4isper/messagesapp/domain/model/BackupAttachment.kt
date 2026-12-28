package com.m4isper.messagesapp.domain.model

/**
 * Вложение MMS в локальном JSON-бэкапе: тип, имя файла и (в собственном экспорте)
 * содержимое части в base64, чтобы переписка восстанавливалась вместе с медиа.
 */
data class BackupAttachment(
    val contentType: String,
    val fileName: String = "",
    val dataBase64: String? = null,
)
