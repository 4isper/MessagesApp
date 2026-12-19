package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import kotlinx.coroutines.flow.Flow

class ObserveConversationsUseCase(
    private val repository: ConversationRepository,
) {
    operator fun invoke(): Flow<List<ConversationSummary>> = repository.observeConversations()
}
