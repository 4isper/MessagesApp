package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore

/** Блокирует один номер: сообщения с него скрываются и не уведомляют. */
class BlockAddressUseCase(
    private val blockStore: BlockStore,
) {
    suspend operator fun invoke(address: String) {
        val trimmed = address.trim()
        if (trimmed.isNotEmpty()) blockStore.block(trimmed)
    }
}
