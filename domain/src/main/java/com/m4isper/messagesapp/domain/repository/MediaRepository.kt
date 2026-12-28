package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.MediaItem

/** Все нетекстовые вложения MMS из системного провайдера для витрины «Медиа и файлы». */
interface MediaRepository {
    suspend fun loadMedia(): List<MediaItem>
}
