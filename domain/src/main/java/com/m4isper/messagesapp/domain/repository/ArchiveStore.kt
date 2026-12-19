package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Локальный архив диалогов: множество id веток, скрытых из основного списка.
 * Сообщения при этом остаются в системном провайдере.
 */
interface ArchiveStore {
    fun observeArchivedThreadIds(): Flow<Set<Long>>

    suspend fun setArchived(
        threadId: Long,
        archived: Boolean,
    )
}
