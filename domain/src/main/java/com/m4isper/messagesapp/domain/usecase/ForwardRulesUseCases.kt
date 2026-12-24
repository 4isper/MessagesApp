package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.matchingForwardRules
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.MessageSender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ObserveForwardRulesUseCase(
    private val store: ForwardRulesStore,
) {
    operator fun invoke(): Flow<ForwardRules> = store.observeRules()
}

class SetForwardRulesUseCase(
    private val store: ForwardRulesStore,
) {
    suspend operator fun invoke(rules: ForwardRules) = store.setRules(rules)
}

/**
 * Пересылает входящее текстовое сообщение на номера из подходящих правил.
 * Отправитель, совпадающий с адресатом, пропускается (защита от петли), одинаковые
 * адресаты схлопываются; возвращает число поставленных в очередь пересылок.
 */
class ForwardIncomingUseCase(
    private val store: ForwardRulesStore,
    private val sender: MessageSender,
) {
    suspend operator fun invoke(
        address: String,
        body: String,
        subscriptionId: Int? = null,
    ): Int {
        val matched = matchingForwardRules(address, body, store.observeRules().first())
        val targets =
            matched
                .map { rule -> rule.target.trim() }
                .filter { target -> target.any(Char::isDigit) && !sameAddress(target, address) }
                .distinct()
        var forwarded = 0
        for (target in targets) {
            val result = sender.send(null, target, body, subscriptionId)
            if (result is SendMessageResult.Queued) forwarded++
        }
        return forwarded
    }
}
