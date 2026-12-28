package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ChatFolders
import kotlinx.coroutines.flow.Flow

/** Локальные папки чатов и распределение веток по папкам. */
interface ChatFolderStore {
    fun observeFolders(): Flow<ChatFolders>

    suspend fun setFolders(folders: ChatFolders)

    /** Забывает назначения веток, которых нет в [existingThreadIds], и ссылки на пропавшие папки. */
    suspend fun prune(existingThreadIds: Set<Long>)
}
