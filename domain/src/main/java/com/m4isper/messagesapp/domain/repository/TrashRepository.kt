package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.TrashEntry
import kotlinx.coroutines.flow.Flow

/** Корзина удалённых чатов: копии в приватном хранилище, восстановление и автоочистка. */
interface TrashRepository {
    fun observeEntries(): Flow<List<TrashEntry>>

    /** Сохраняет чат в корзину; возвращает id записи или `null`, если записать не удалось. */
    suspend fun save(
        title: String,
        messages: List<BackupMessage>,
        deletedAtMillis: Long,
        sourceThreadId: Long?,
    ): String?

    /** Возвращает сообщения чата в провайдер; при успехе запись удаляется из корзины. */
    suspend fun restore(id: String): Boolean

    /** Удаляет запись из корзины навсегда. */
    suspend fun remove(id: String)

    /** Удаляет все записи корзины навсегда. */
    suspend fun removeAll()

    /** Удаляет записи старше 30 дней по времени [nowMillis]. */
    suspend fun prune(nowMillis: Long)
}
