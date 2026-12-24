package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import kotlinx.coroutines.flow.Flow

interface ConversationRepository {
    /** Диалоги, новые сверху; поток обновляется при изменении SMS/MMS в провайдере. */
    fun observeConversations(): Flow<List<ConversationSummary>>

    /** Помечает все сообщения диалога прочитанными. */
    suspend fun markRead(threadId: Long)

    /** Возвращает непрочитанность диалогу: последнее сообщение становится непрочитанным. */
    suspend fun markUnread(threadId: Long)

    /** Ищет сообщения по тексту во всех ветках, новые сверху. */
    suspend fun searchMessages(
        query: String,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): List<SearchMessageHit>

    /** Загружает сообщения по ключам `sms-<id>` / `mms-<id>` (избранное), новые сверху. */
    suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit>

    /** Все SMS и MMS для локального экспорта. */
    suspend fun loadMessagesForBackup(): List<BackupMessage>

    /** Сообщения выбранных веток для экспорта; `null` — все переписки. */
    suspend fun loadMessagesForBackup(threadIds: Set<Long>?): List<BackupMessage> = loadMessagesForBackup()

    /** Записывает импортированные SMS в провайдер, пропуская уже существующие записи. */
    suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult

    /** Удаляет диалог вместе со всеми сообщениями; false, если удалить не позволили права. */
    suspend fun deleteConversation(threadId: Long): Boolean

    /**
     * id всех непустых веток провайдера. Нужен для чистки локальных данных
     * удалённых чатов; при ошибке чтения провайдера бросает исключение, чтобы
     * вызывающий код не принял пустой список за «чатов нет» и ничего не стёр.
     */
    suspend fun existingThreadIds(): Set<Long> = emptySet()

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 50
    }
}
