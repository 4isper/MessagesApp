package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.PinnedMessageStore

/** Закрепляет или открепляет сообщение по ключу `sms-<id>` / `mms-<id>`. */
class SetMessagePinnedUseCase(
    private val store: PinnedMessageStore,
) {
    suspend operator fun invoke(
        key: String,
        pinned: Boolean,
    ) {
        if (key.isBlank()) return
        store.setPinned(key.trim(), pinned)
    }
}
