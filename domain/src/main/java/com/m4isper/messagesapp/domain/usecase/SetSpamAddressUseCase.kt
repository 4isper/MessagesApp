package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SpamStore

/** Помечает адрес спамом (папка «Спам») или возвращает его в обычные диалоги. */
class SetSpamAddressUseCase(
    private val store: SpamStore,
) {
    suspend operator fun invoke(
        address: String,
        spam: Boolean,
    ) = store.setSpam(address, spam)
}
