package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.repository.ChatFolderStore
import kotlinx.coroutines.flow.Flow

class ObserveChatFoldersUseCase(
    private val store: ChatFolderStore,
) {
    operator fun invoke(): Flow<ChatFolders> = store.observeFolders()
}

class SetChatFoldersUseCase(
    private val store: ChatFolderStore,
) {
    suspend operator fun invoke(folders: ChatFolders) = store.setFolders(folders)
}
