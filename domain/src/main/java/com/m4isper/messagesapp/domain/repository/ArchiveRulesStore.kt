package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ArchiveRules
import kotlinx.coroutines.flow.Flow

/** Хранилище локальных правил автоматической архивации входящих. */
interface ArchiveRulesStore {
    fun observeRules(): Flow<ArchiveRules>

    suspend fun setRules(rules: ArchiveRules)
}
