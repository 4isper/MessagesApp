package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.isSpamMessage
import com.m4isper.messagesapp.domain.repository.SpamStore
import kotlinx.coroutines.flow.first

/** Входящее спам: адрес уже в папке спама или сработало одно из правил. */
class IsSpamMessageUseCase(
    private val store: SpamStore,
) {
    suspend operator fun invoke(
        address: String,
        body: String,
        isKnownContact: Boolean,
    ): Boolean {
        if (store.isSpam(address)) return true
        val rules = store.observeSpamRules().first()
        return isSpamMessage(address, body, isKnownContact, rules)
    }
}
