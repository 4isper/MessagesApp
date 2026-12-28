package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ScheduledMessage
import kotlinx.coroutines.flow.Flow

/** Отложенные SMS: переживают перезапуск, отправляются будильником. */
interface ScheduledMessageStore {
    fun observeScheduledMessages(): Flow<List<ScheduledMessage>>

    suspend fun add(message: ScheduledMessage)

    suspend fun remove(id: String)
}
