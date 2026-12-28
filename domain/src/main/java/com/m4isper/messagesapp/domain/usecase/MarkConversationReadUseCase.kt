package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationRepository

class MarkConversationReadUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(threadId: Long) = repository.markRead(threadId)
}
