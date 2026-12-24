package com.m4isper.messagesapp.domain.model

/** Вложение MMS из любого чата для общей витрины «Медиа и файлы». */
data class MediaItem(
    val partId: Long,
    val mmsId: Long,
    val threadId: Long,
    val contentType: String,
    val fileName: String = "",
    val dateMillis: Long = 0L,
) {
    val attachment: MmsAttachment
        get() = MmsAttachment(partId = partId, contentType = contentType, fileName = fileName)
}
