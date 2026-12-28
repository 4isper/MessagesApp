package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.TextExportChat
import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.backup.buildHtmlExport
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.ConversationRepository

/** Собирает самодостаточный HTML выбранных чатов с фото MMS в data-URL. */
class BuildHtmlExportUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(
        conversations: List<ConversationSummary>,
        exportedAtMillis: Long,
        options: TextExportOptions,
    ): String {
        if (conversations.isEmpty()) return ""
        val messages = repository.loadMessagesForBackup(conversations.map { it.threadId }.toSet())
        val byThread = messages.groupBy { it.threadId }
        val chats =
            conversations.map { conversation ->
                TextExportChat(
                    title = conversation.title,
                    isGroup = conversation.isGroup,
                    messages = byThread[conversation.threadId].orEmpty(),
                )
            }
        return buildHtmlExport(chats, exportedAtMillis, options)
    }
}
