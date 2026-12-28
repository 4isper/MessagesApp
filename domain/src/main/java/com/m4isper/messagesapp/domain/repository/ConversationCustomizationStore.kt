package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ConversationCustomization
import kotlinx.coroutines.flow.Flow

/** Локальные имена, заметки и цвета чатов; хранятся только на устройстве. */
interface ConversationCustomizationStore {
    fun observeCustomizations(): Flow<Map<Long, ConversationCustomization>>

    /** Пустая настройка удаляет запись для [threadId]. */
    suspend fun setCustomization(
        threadId: Long,
        customization: ConversationCustomization,
    )

    /** Удаляет оформление веток, которых нет в [existingThreadIds]. */
    suspend fun prune(existingThreadIds: Set<Long>)
}
