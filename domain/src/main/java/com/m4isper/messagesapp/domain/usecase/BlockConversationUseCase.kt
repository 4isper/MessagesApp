package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.BlockStore

/**
 * Блокирует всех участников диалога: сообщения с этих номеров перестают
 * показываться в списке и присылать уведомления.
 */
class BlockConversationUseCase(
    private val blockStore: BlockStore,
) {
    suspend operator fun invoke(conversation: ConversationSummary) {
        conversation.participants
            .map { it.address }
            .filter { it.isNotBlank() }
            .forEach { address -> blockStore.block(address) }
    }
}
