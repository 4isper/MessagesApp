package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.ForwardRules
import kotlinx.coroutines.flow.Flow

/** Локальные правила пересылки входящих SMS и MMS на другой номер. */
interface ForwardRulesStore {
    fun observeRules(): Flow<ForwardRules>

    suspend fun setRules(rules: ForwardRules)
}
