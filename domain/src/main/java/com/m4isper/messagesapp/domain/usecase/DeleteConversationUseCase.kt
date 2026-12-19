package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationRepository

class DeleteConversationUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(threadId: Long): Boolean = repository.deleteConversation(threadId)
}
