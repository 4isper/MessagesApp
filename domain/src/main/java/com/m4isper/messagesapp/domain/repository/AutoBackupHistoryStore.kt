package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import kotlinx.coroutines.flow.Flow

/** Локальная история последних автобэкапов: новые записи сверху, старые вытесняются. */
interface AutoBackupHistoryStore {
    fun observeHistory(): Flow<List<AutoBackupRecord>>

    suspend fun record(record: AutoBackupRecord)
}
