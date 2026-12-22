package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.StarredStore

/** Ставит или снимает звёздочку избранного сообщения по ключу `sms-<id>` / `mms-<id>`. */
class SetMessageStarredUseCase(
    private val store: StarredStore,
) {
    suspend operator fun invoke(
        key: String,
        starred: Boolean,
    ) {
        if (key.isBlank()) return
        store.setStarred(key.trim(), starred)
    }
}
