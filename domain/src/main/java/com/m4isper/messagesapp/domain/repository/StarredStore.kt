package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Избранные (помеченные звёздочкой) сообщения: множество ключей вида
 * `sms-<id>` и `mms-<id>` — те же ключи, что у [com.m4isper.messagesapp.domain.model.Message.stableKey].
 */
interface StarredStore {
    fun observeStarredKeys(): Flow<Set<String>>

    suspend fun setStarred(
        key: String,
        starred: Boolean,
    )
}
