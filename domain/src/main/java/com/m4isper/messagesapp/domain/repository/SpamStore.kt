package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.SpamRules
import kotlinx.coroutines.flow.Flow

/** Правила спама и адреса, уже отнесённые к спаму (вручную или фильтром). */
interface SpamStore {
    fun observeSpamRules(): Flow<SpamRules>

    fun observeSpamAddresses(): Flow<Set<String>>

    suspend fun setSpamRules(rules: SpamRules)

    suspend fun setSpam(
        address: String,
        spam: Boolean,
    )

    suspend fun isSpam(address: String): Boolean
}
