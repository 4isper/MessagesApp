package com.m4isper.messagesapp.data.repository

import android.content.Context
import com.m4isper.messagesapp.data.common.observeUris
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsUris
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

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MessageRepositoryImpl(
    private val context: Context,
    private val reader: SmsReaderDataSource,
) : MessageRepository {
    override fun observeMessages(threadId: Long): Flow<List<Message>> =
        context.contentResolver
            .observeUris(SmsUris.SMS, SmsUris.MMS)
            .map { reader.loadMessages(threadId) }
            .flowOn(Dispatchers.IO)
}
