package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.matchesHit
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository

/**
 * Полнотекстовый поиск с операторами: обычный текст ищется по телу/адресу,
 * а `от:`, `есть:вложение`, `непрочитанные`, `после:` и `до:` фильтруют выдачу.
 * Запрос только из операторов берёт свежие сообщения и применяет фильтры.
 */
class SearchMessagesUseCase(
    private val repository: ConversationRepository,
) {
    suspend operator fun invoke(query: String): List<SearchMessageHit> {
        val parsed = parseSearchQuery(query)
        if (parsed.isEmpty) return emptyList()
        val seed = parsed.text.trim().ifEmpty { parsed.from.orEmpty() }
        return repository.searchMessages(seed).filter(parsed::matchesHit)
    }
}
