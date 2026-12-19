package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.BlockStore
import kotlinx.coroutines.flow.Flow

/** Заблокированные номера в порядке добавления не гарантируются: множество без дублей. */
class ObserveBlockedAddressesUseCase(
    private val blockStore: BlockStore,
) {
    operator fun invoke(): Flow<Set<String>> = blockStore.observeBlockedAddresses()
}
