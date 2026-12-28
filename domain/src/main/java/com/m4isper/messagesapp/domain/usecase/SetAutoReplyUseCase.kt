package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.model.QuietHours
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Настройки автоответа: включение, текст и окно расписания. */
class SetAutoReplyUseCase(
    private val store: SettingsStore,
) {
    suspend fun setEnabled(enabled: Boolean) = store.setAutoReplyEnabled(enabled)

    suspend fun setText(text: String) = store.setAutoReplyText(AutoReply.normalizeText(text))

    suspend fun setStart(minutes: Int) = store.setAutoReplyStart(QuietHours.normalizeMinutes(minutes))

    suspend fun setEnd(minutes: Int) = store.setAutoReplyEnd(QuietHours.normalizeMinutes(minutes))

    /** Отвечать автоответом только контактам из телефонной книги. */
    suspend fun setContactsOnly(enabled: Boolean) = store.setAutoReplyContactsOnly(enabled)
}
