package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore

/** Снимает блокировку с номера: диалог с ним снова появится в списке. */
class UnblockAddressUseCase(
    private val blockStore: BlockStore,
) {
    suspend operator fun invoke(address: String) = blockStore.unblock(address)
}
