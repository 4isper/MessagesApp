package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository

class SearchMessagesUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(query: String): List<SearchMessageHit> =
        if (query.isBlank()) emptyList() else repository.searchMessages(query.trim())
}
