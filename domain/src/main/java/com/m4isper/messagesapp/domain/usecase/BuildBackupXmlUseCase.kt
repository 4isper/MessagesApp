package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.buildBackupXml
import com.m4isper.messagesapp.domain.repository.ConversationRepository

/** Собирает XML SMS Backup & Restore для всех или выбранных переписок. */
class BuildBackupXmlUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(threadIds: Set<Long>? = null): String {
        val messages = repository.loadMessagesForBackup(threadIds)
        return buildBackupXml(messages, System.currentTimeMillis())
    }
}
