package com.m4isper.messagesapp.data.repository

import android.content.Context
import com.m4isper.messagesapp.data.common.PROVIDER_QUIET_MILLIS
import com.m4isper.messagesapp.data.common.debounceProviderChanges
import com.m4isper.messagesapp.data.common.observeUris
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.mms.SharedPrefsMmsReportStore
import com.m4isper.messagesapp.data.sms.LocalReadStore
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
import kotlinx.coroutines.flow.first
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
    private val mmsReports: SharedPrefsMmsReportStore,
    private val contacts: ContactsLookupDataSource,
    private val localReadStore: LocalReadStore,
) : MessageRepository {
    override fun observeMessages(threadId: Long): Flow<List<Message>> =
        combine(
            context.contentResolver
                .observeUris(SmsUris.SMS, SmsUris.MMS)
                .debounceProviderChanges(PROVIDER_QUIET_MILLIS),
            deliveryStore.states,
            mmsReports.states,
            localReadStore.state,
        ) { _, deliveries, mmsDeliveries, localRead ->
            reader
                .loadMessages(threadId, localRead)
                .forDisplay(deliveries, mmsDeliveries)
        }.flowOn(Dispatchers.IO)

    override suspend fun loadRecentMessages(
        threadId: Long,
        limit: Int,
    ): List<Message> =
        withContext(Dispatchers.IO) {
            if (limit <= 0) return@withContext emptyList()
            val deliveries = deliveryStore.states.first()
            val mmsDeliveries = mmsReports.states.first()
            reader
                .loadRecentMessages(threadId, limit, localReadStore.state.value)
                .forDisplay(deliveries, mmsDeliveries)
        }

    /**
     * Подмешивает отчёты доставки и имя отправителя. Адрес резолвится один раз
     * на всю загрузку: в длинной ветке это один запрос контактов вместо тысяч.
     */
    private fun List<Message>.forDisplay(
        deliveries: Map<Long, DeliveryState>,
        mmsDeliveries: Map<Long, DeliveryState>,
    ): List<Message> {
        val labels = mutableMapOf<String, String>()
        return map { message ->
            message.withDelivery(deliveries, mmsDeliveries).withSenderLabel(labels)
        }
    }

    private fun Message.withSenderLabel(labels: MutableMap<String, String>): Message =
        if (isOutgoing || address.isBlank()) {
            this
        } else {
            copy(senderLabel = labels.getOrPut(address) { contacts.lookup(address).label })
        }

    override suspend fun deleteMessage(message: Message): Boolean =
        withContext(Dispatchers.IO) {
            val deleted = writer.deleteMessage(message.id, message.isMms)
            if (deleted) {
                if (message.isMms) mmsReports.clear(message.id) else deliveryStore.clear(message.id)
            }
            deleted
        }
}

/** Подмешивает локальный отчёт о доставке/прочтении к исходящим сообщениям из провайдера. */
private fun Message.withDelivery(
    deliveries: Map<Long, DeliveryState>,
    mmsDeliveries: Map<Long, DeliveryState>,
): Message =
    when {
        !isOutgoing || delivery != null -> this
        isMms -> copy(delivery = mmsDeliveries[id])
        else -> copy(delivery = deliveries[id])
    }
