package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.StorageUsage

/** Сводка по хранилищу сообщений и очистка: удаление вложений MMS или всех сообщений. */
interface StorageRepository {
    suspend fun loadUsage(): StorageUsage

    /** Удаляет все SMS и MMS из провайдера; false — провайдер не позволил запись. */
    suspend fun deleteAllMessages(): Boolean

    /** Удаляет нетекстовые части MMS (фото, аудио, файлы), оставляя тексты; false при ошибке. */
    suspend fun deleteMmsAttachments(): Boolean
}
