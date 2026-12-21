package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SpamRules
import com.m4isper.messagesapp.domain.repository.SpamStore
import kotlinx.coroutines.flow.Flow

class ObserveSpamRulesUseCase(
    private val store: SpamStore,
) {
    operator fun invoke(): Flow<SpamRules> = store.observeSpamRules()
}
