package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.matchingForwardRules
import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.ForwardSimChoice
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.MmsSender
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
 * Пересылает входящее сообщение на номера из подходящих включённых правил.
 * SMS уходит текстом через [MessageSender], MMS с вложениями — через [MmsSender].
 * SIM выбирается правилом (входящая или по умолчанию); отправитель, совпадающий
 * с адресатом, пропускается (защита от петли), одинаковые адресаты схлопываются.
 * Возвращает число поставленных в очередь пересылок.
 */
class ForwardIncomingUseCase(
    private val store: ForwardRulesStore,
    private val sender: MessageSender,
    private val mmsSender: MmsSender,
) {
    suspend operator fun invoke(
        address: String,
        body: String,
        subscriptionId: Int? = null,
        subject: String = "",
        attachments: List<MmsAttachmentDraft> = emptyList(),
    ): Int {
        val matched = matchingForwardRules(address, body, store.observeRules().first())
        val hasContent = body.isNotBlank() || attachments.isNotEmpty() || subject.isNotBlank()
        val targets =
            matched
                .mapNotNull { rule ->
                    val target = rule.target.trim()
                    val valid = target.any(Char::isDigit) && !sameAddress(target, address)
                    if (valid) target to rule.simChoice else null
                }.distinctBy { (target, _) -> target }
        if (!hasContent) return 0
        var forwarded = 0
        for ((target, simChoice) in targets) {
            val simId = if (simChoice == ForwardSimChoice.INCOMING) subscriptionId else null
            val result =
                if (attachments.isNotEmpty()) {
                    mmsSender.send(
                        threadId = null,
                        addresses = listOf(target),
                        body = body,
                        subject = subject,
                        attachments = attachments,
                        subscriptionId = simId,
                    )
                } else {
                    sender.send(null, target, body, simId)
                }
            if (result is SendMessageResult.Queued) forwarded++
        }
        return forwarded
    }
}
