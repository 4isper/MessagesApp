package com.m4isper.messagesapp.data.repository

import android.content.Context
import com.m4isper.messagesapp.data.common.observeUris
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.sms.SmsWriterDataSource
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class ConversationRepositoryImpl(
    private val context: Context,
    private val reader: SmsReaderDataSource,
    private val writer: SmsWriterDataSource,
    private val contacts: ContactsLookupDataSource,
) : ConversationRepository {
    override fun observeConversations(): Flow<List<ConversationSummary>> =
        context.contentResolver
            .observeUris(SmsUris.SMS, SmsUris.MMS, SmsUris.CONVERSATIONS)
            .map { loadConversations() }
            .flowOn(Dispatchers.IO)

    override suspend fun markRead(threadId: Long) = withContext(Dispatchers.IO) { writer.markThreadRead(threadId) }

    override suspend fun deleteConversation(threadId: Long): Boolean =
        withContext(Dispatchers.IO) { writer.deleteThread(threadId) }

    private fun loadConversations(): List<ConversationSummary> {
        // Пустые ветки (без единого сообщения) в списке не нужны.
        val rows = reader.loadConversationRows().filter { it.messageCount > 0 }
        val canonical = reader.loadCanonicalAddresses(rows.flatMap { it.recipientIds }.toSet())
        val unread = reader.loadUnreadCounts()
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
}
