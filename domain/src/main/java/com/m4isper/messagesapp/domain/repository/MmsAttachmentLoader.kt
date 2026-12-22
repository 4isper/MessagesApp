package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad

/** Загрузка выбранного пользователем файла (content:// URI) во вложение MMS. */
interface MmsAttachmentLoader {
    suspend fun load(uri: String): MmsAttachmentLoad
}
