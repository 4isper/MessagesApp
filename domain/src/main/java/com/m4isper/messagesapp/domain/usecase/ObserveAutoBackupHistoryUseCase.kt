package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AutoBackupRecord
import com.m4isper.messagesapp.domain.repository.AutoBackupHistoryStore
import kotlinx.coroutines.flow.Flow

/** История последних автобэкапов (успешные и неудачные), новые сверху. */
class ObserveAutoBackupHistoryUseCase(
    private val store: AutoBackupHistoryStore,
) {
    operator fun invoke(): Flow<List<AutoBackupRecord>> = store.observeHistory()
}
