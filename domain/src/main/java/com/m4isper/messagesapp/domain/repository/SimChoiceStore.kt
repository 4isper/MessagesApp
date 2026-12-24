package com.m4isper.messagesapp.domain.repository

/**
 * Локальный выбор SIM для диалога. Ключ — [com.m4isper.messagesapp.domain.conversations.simKey];
 * `null` означает «SIM по умолчанию».
 */
interface SimChoiceStore {
    suspend fun chosenSim(key: String): Int?

    suspend fun setChosenSim(
        key: String,
        subscriptionId: Int?,
    )

    /** Удаляет выбор SIM для веток, которых нет в [existingThreadIds] (ключи-адреса не трогает). */
    suspend fun prune(existingThreadIds: Set<Long>)
}
