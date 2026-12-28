package com.m4isper.messagesapp.data.sms

import com.m4isper.messagesapp.domain.model.IncomingSmsPart
import com.m4isper.messagesapp.domain.model.SavedIncomingSms
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Сохраняет входящие SMS в провайдер. Приложение — SMS-приложение по умолчанию,
 * поэтому системный провайдер сам входящие не пишет: это делает приёмник.
 */
@Inject
@SingleIn(AppScope::class)
class IncomingSmsHandler(
    private val writer: SmsWriterDataSource,
) {
    suspend fun save(parts: List<IncomingSmsPart>): List<SavedIncomingSms> =
        withContext(Dispatchers.IO) {
            parts
                .groupBy { it.address to it.timestampMillis }
                .mapNotNull { (key, group) ->
                    val body = group.joinToString(separator = "") { it.body }
                    val threadId = writer.insertInbox(key.first, body, key.second, group.first().subscriptionId)
                    threadId?.let {
                        SavedIncomingSms(
                            threadId = it,
                            address = key.first,
                            body = body,
                            subscriptionId = group.first().subscriptionId,
                        )
                    }
                }
        }
}
