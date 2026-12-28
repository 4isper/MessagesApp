package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.matchesHit
import com.m4isper.messagesapp.domain.conversations.parseSearchQuery
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.StarredStore
import kotlinx.coroutines.flow.first

/**
 * Полнотекстовый поиск с операторами: обычный текст ищется по телу/адресу,
 * а `от:`, `есть:вложение`, `есть:фото`, `непрочитанные`, `избранные`, `после:`
 * и `до:` фильтруют выдачу. Запрос только из операторов берёт свежие сообщения
 * (или сразу избранные при `избранные`) и применяет фильтры.
 */
class SearchMessagesUseCase(
    private val repository: ConversationRepository,
    private val starredStore: StarredStore,
) {
    suspend operator fun invoke(query: String): List<SearchMessageHit> {
        val parsed = parseSearchQuery(query)
        if (parsed.isEmpty) return emptyList()
        val starredKeys =
            if (parsed.isStarred) {
                starredStore.observeStarredKeys().first()
            } else {
                null
            }
        val seed = parsed.text.trim().ifEmpty { parsed.from.orEmpty() }
        val hits =
            when {
                starredKeys != null && starredKeys.isEmpty() -> emptyList()
                starredKeys != null && seed.isEmpty() -> repository.loadMessagesByKeys(starredKeys)
                else -> repository.searchMessages(seed)
            }
        return hits.filter(parsed::matchesHit).filter { hit -> starredKeys == null || hit.messageKey in starredKeys }
    }
}
