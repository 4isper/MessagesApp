package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.repository.MessageRepository

class DeleteMessageUseCase(
    private val repository: MessageRepository,
) {
    suspend operator fun invoke(message: Message): Boolean = repository.deleteMessage(message)
}
