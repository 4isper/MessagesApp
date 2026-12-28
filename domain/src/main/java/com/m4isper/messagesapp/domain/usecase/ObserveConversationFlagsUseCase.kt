package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ConversationFlags
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import kotlinx.coroutines.flow.Flow

class ObserveConversationFlagsUseCase(
    private val store: ConversationFlagsStore,
) {
    operator fun invoke(): Flow<ConversationFlags> = store.observeFlags()
}
