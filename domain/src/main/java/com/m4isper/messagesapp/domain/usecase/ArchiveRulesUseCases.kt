package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.shouldArchiveByRules
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ObserveArchiveRulesUseCase(
    private val store: ArchiveRulesStore,
) {
    operator fun invoke(): Flow<ArchiveRules> = store.observeRules()
}

class SetArchiveRulesUseCase(
    private val store: ArchiveRulesStore,
) {
    suspend operator fun invoke(rules: ArchiveRules) = store.setRules(rules)
}

/** Проверяет входящее на правила архивации (маски номеров и ключевые слова). */
class ShouldArchiveIncomingUseCase(
    private val store: ArchiveRulesStore,
) {
    suspend operator fun invoke(
        address: String,
        body: String,
    ): Boolean {
        val rules = store.observeRules().first()
        return !rules.isEmpty && shouldArchiveByRules(address, body, rules)
    }
}
