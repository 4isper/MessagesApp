package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.backup.TextExportChat
import com.m4isper.messagesapp.domain.backup.TextExportOptions
import com.m4isper.messagesapp.domain.backup.buildTextExport
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.ConversationRepository

/**
 * Собирает читаемый текстовый экспорт выбранных чатов: заголовки берёт из списка
 * диалогов, сообщения — из одной выгрузки провайдера, сгруппированной по веткам.
 */
class BuildTextExportUseCase(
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
        return buildTextExport(chats, exportedAtMillis, options)
    }
}
