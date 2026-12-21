package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.repository.SpamStore

class SetSpamRulesUseCase(
    private val store: SpamStore,
) {
    suspend operator fun invoke(rules: SpamRules) = store.setSpamRules(rules)
}
