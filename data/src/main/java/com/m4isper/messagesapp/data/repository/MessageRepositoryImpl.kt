package com.m4isper.messagesapp.data.repository

import android.content.Context
import com.m4isper.messagesapp.data.common.observeUris
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.sms.SmsWriterDataSource
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.repository.MessageRepository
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
class MessageRepositoryImpl(
    private val context: Context,
    private val reader: SmsReaderDataSource,
    private val writer: SmsWriterDataSource,
) : MessageRepository {
    override fun observeMessages(threadId: Long): Flow<List<Message>> =
        context.contentResolver
            .observeUris(SmsUris.SMS, SmsUris.MMS)
            .map { reader.loadMessages(threadId) }
            .flowOn(Dispatchers.IO)

    override suspend fun deleteMessage(message: Message): Boolean =
        withContext(Dispatchers.IO) { writer.deleteMessage(message.id, message.isMms) }
}
