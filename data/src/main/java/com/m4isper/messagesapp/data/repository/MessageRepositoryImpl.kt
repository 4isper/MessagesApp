package com.m4isper.messagesapp.data.repository

import android.content.Context
import com.m4isper.messagesapp.data.common.observeUris
import com.m4isper.messagesapp.data.sms.SharedPrefsDeliveryStore
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.data.sms.SmsWriterDataSource
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.repository.MessageRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MessageRepositoryImpl(
    private val context: Context,
    private val reader: SmsReaderDataSource,
    private val writer: SmsWriterDataSource,
    private val deliveryStore: SharedPrefsDeliveryStore,
) : MessageRepository {
    override fun observeMessages(threadId: Long): Flow<List<Message>> =
        combine(
            context.contentResolver.observeUris(SmsUris.SMS, SmsUris.MMS),
            deliveryStore.states,
        ) { _, deliveries ->
            reader.loadMessages(threadId).map { message -> message.withDelivery(deliveries) }
        }.flowOn(Dispatchers.IO)

    override suspend fun deleteMessage(message: Message): Boolean =
        withContext(Dispatchers.IO) {
            val deleted = writer.deleteMessage(message.id, message.isMms)
            if (deleted && !message.isMms) deliveryStore.clear(message.id)
            deleted
        }
}

/** Подмешивает локальный отчёт о доставке к исходящим SMS из провайдера. */
private fun Message.withDelivery(deliveries: Map<Long, DeliveryState>): Message =
    if (isOutgoing && !isMms && delivery == null) copy(delivery = deliveries[id]) else this
