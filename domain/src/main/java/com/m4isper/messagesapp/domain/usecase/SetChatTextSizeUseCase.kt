package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ChatTextSize
import com.m4isper.messagesapp.domain.repository.SettingsStore

class SetChatTextSizeUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(size: ChatTextSize) = store.setChatTextSize(size)
}
