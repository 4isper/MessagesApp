package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.ConversationRepository

class MarkConversationUnreadUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(threadId: Long) = repository.markUnread(threadId)
}
