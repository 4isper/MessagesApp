package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.ScheduledAttachment

/** Кодирование метаданных вложений отложенной MMS в строковые extras будильника. */
internal object ScheduledMmsExtras {
    private const val SEPARATOR = '\t'
    private const val INDEX_CONTENT_TYPE = 0
    private const val INDEX_FILE_NAME = 1
    private const val INDEX_PATH = 2
    private const val PARTS_COUNT = 3

    fun encode(attachments: List<ScheduledAttachment>): ArrayList<String> =
        attachments.mapTo(ArrayList()) { attachment ->
            listOf(attachment.contentType, attachment.fileName, attachment.filePath).joinToString(SEPARATOR.toString())
        }

    fun decode(values: List<String>?): List<ScheduledAttachment> =
        values.orEmpty().mapNotNull { entry ->
            val parts = entry.split(SEPARATOR)
            val contentType = parts.getOrNull(INDEX_CONTENT_TYPE).orEmpty().trim()
            val filePath = parts.getOrNull(INDEX_PATH).orEmpty().trim()
            if (parts.size == PARTS_COUNT && contentType.isNotEmpty() && filePath.isNotEmpty()) {
                ScheduledAttachment(contentType = contentType, fileName = parts[INDEX_FILE_NAME], filePath = filePath)
            } else {
                null
            }
        }
}
