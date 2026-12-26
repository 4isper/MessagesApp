package com.m4isper.messagesapp.data.repository

import android.content.Context
import com.m4isper.messagesapp.data.common.PROVIDER_QUIET_MILLIS
import com.m4isper.messagesapp.data.common.debounceProviderChanges
import com.m4isper.messagesapp.data.common.observeUris
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.sms.LocalReadState
import com.m4isper.messagesapp.data.sms.LocalReadStore
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsImportDataSource
import com.m4isper.messagesapp.data.sms.SmsKeyLookupDataSource
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsSearchDataSource
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.sms.SmsWriterDataSource
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext

@Suppress("TooManyFunctions") // Репозиторий диалогов: список, чтение, поиск, экспорт, импорт и удаление.
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ConversationRepositoryImpl(
    private val context: Context,
    private val reader: SmsReaderDataSource,
    private val search: SmsSearchDataSource,
    private val keyLookup: SmsKeyLookupDataSource,
    private val writer: SmsWriterDataSource,
    private val importer: SmsImportDataSource,
    private val contacts: ContactsLookupDataSource,
    private val localReadStore: LocalReadStore,
) : ConversationRepository {
    private val listScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val invalidation = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * Единый поток списка для всех экранов, виджетов и ярлыков: один запрос к провайдеру
     * на изменение, последний снимок остаётся в replay-кэше для мгновенного возврата.
     */
    private val sharedConversations: Flow<List<ConversationSummary>> =
        combine(
            merge(
                context.contentResolver
                    .observeUris(SmsUris.SMS, SmsUris.MMS, SmsUris.CONVERSATIONS)
                    .debounceProviderChanges(PROVIDER_QUIET_MILLIS),
                invalidation,
            ),
            localReadStore.state,
        ) { _, localRead -> localRead }
            .conflate()
            .map { localRead -> loadConversations(localRead) }
            .shareIn(listScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), replay = 1)

    override fun observeConversations(): Flow<List<ConversationSummary>> = sharedConversations

    override fun invalidateConversations() {
        invalidation.tryEmit(Unit)
    }

    override suspend fun loadConversationsSnapshot(): List<ConversationSummary> =
        withContext(Dispatchers.IO) { loadConversations(localReadStore.state.value) }

    override suspend fun markRead(threadId: Long) {
        withContext(Dispatchers.IO) {
            writer.markThreadRead(threadId)
            // Провайдер мог молча не применить запись (не SMS-приложение по умолчанию):
            // смотрим, остались ли непрочитанные, и при необходимости помним прочтение локально.
            val states = reader.loadMessageReadStates(threadId)
            if (states.any { (_, providerRead) -> !providerRead }) {
                localReadStore.markThreadRead(threadId, states)
            } else {
                localReadStore.clearThread(threadId)
            }
        }
    }

    override suspend fun markUnread(threadId: Long) {
        withContext(Dispatchers.IO) {
            writer.markThreadUnread(threadId)
            val key = reader.latestMessageKey(threadId) ?: return@withContext
            val providerRead = reader.loadMessageReadStates(threadId)[key] ?: false
            localReadStore.markMessageUnread(threadId, key, providerRead)
        }
    }

    override suspend fun searchMessages(
        query: String,
        limit: Int,
    ): List<SearchMessageHit> =
        withContext(Dispatchers.IO) {
            val localRead = localReadStore.state.value
            search
                .searchSms(query, limit)
                .map { hit -> hit.withLocalRead(localRead).copy(senderLabel = senderLabelOf(hit.address)) }
        }

    override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> =
        withContext(Dispatchers.IO) {
            val localRead = localReadStore.state.value
            keyLookup
                .loadByKeys(keys)
                .map { hit -> hit.withLocalRead(localRead).copy(senderLabel = senderLabelOf(hit.address)) }
        }

    private fun SearchMessageHit.withLocalRead(localRead: LocalReadState): SearchMessageHit =
        copy(isRead = localRead.effectiveRead(messageKey, isRead))

    override suspend fun loadMessagesForBackup(): List<BackupMessage> = loadMessagesForBackup(null)

    override suspend fun loadMessagesForBackup(threadIds: Set<Long>?): List<BackupMessage> =
        withContext(Dispatchers.IO) { search.loadBackupMessages(threadIds) }

    override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult =
        withContext(Dispatchers.IO) { importer.importMessages(messages) }

    private fun senderLabelOf(address: String): String = if (address.isBlank()) "" else contacts.lookup(address).label

    override suspend fun deleteConversation(threadId: Long): Boolean =
        withContext(Dispatchers.IO) { writer.deleteThread(threadId) }

    override suspend fun existingThreadIds(): Set<Long> =
        withContext(Dispatchers.IO) {
            val uri =
                SmsUris.CONVERSATIONS
                    .buildUpon()
                    .appendQueryParameter("simple", "true")
                    .build()
            val cursor =
                context.contentResolver.query(
                    uri,
                    arrayOf(SmsColumns.ID, SmsColumns.MESSAGE_COUNT),
                    null,
                    null,
                    null,
                ) ?: throw IllegalStateException("Conversations provider returned no cursor")
            cursor.use { rows ->
                buildSet {
                    while (rows.moveToNext()) {
                        if (rows.getInt(1) > 0) add(rows.getLong(0))
                    }
                }
            }
        }

    private fun loadConversations(localRead: LocalReadState): List<ConversationSummary> {
        // Пустые ветки (без единого сообщения) в списке не нужны.
        val rows = reader.loadConversationRows().filter { it.messageCount > 0 }
        val canonical = reader.loadCanonicalAddresses(rows.flatMap { it.recipientIds }.toSet())
        val unread = reader.loadUnreadCounts(localRead)
        return rows.map { row ->
            val participants =
                row.recipientIds
                    .mapNotNull(canonical::get)
                    .distinct()
                    .map(contacts::lookup)
            ConversationSummary(
                threadId = row.threadId,
                participants = participants,
                snippet = row.snippet,
                dateMillis = row.dateMillis,
                unreadCount = unread[row.threadId] ?: 0,
                messageCount = row.messageCount,
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
