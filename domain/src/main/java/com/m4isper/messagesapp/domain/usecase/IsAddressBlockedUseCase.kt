package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore

/** Проверяет, заблокирован ли номер: нужно приёмнику входящих SMS. */
class IsAddressBlockedUseCase(
    private val blockStore: BlockStore,
) {
    suspend operator fun invoke(address: String): Boolean = blockStore.isBlocked(address)
}
