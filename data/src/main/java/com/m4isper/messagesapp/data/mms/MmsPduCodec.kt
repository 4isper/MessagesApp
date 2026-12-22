package com.m4isper.messagesapp.data.mms

import com.m4isper.messagesapp.data.mmslib.pdu.EncodedStringValue
import com.m4isper.messagesapp.data.mmslib.pdu.GenericPdu
import com.m4isper.messagesapp.data.mmslib.pdu.NotificationInd
import com.m4isper.messagesapp.data.mmslib.pdu.PduBody
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.mmslib.pdu.PduParser
import com.m4isper.messagesapp.data.mmslib.pdu.RetrieveConf
import com.m4isper.messagesapp.domain.model.MmsNotification
import com.m4isper.messagesapp.domain.model.MmsPartData
import com.m4isper.messagesapp.domain.model.RetrievedMms
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Разбор MMS PDU: WAP-push уведомления (M-Notification.ind) и загруженного
 * сообщения (M-Retrieve.conf). Кодек — вендоренная Apache-2.0 библиотека AOSP
 * (com.m4isper.messagesapp.data.mmslib), здесь только маппинг в доменные модели.
 */
@Inject
@SingleIn(AppScope::class)
class MmsPduCodec {
    fun parseNotification(pdu: ByteArray): MmsNotification? {
        val parsed =
            if (pdu.isNotEmpty() && pdu.size <= MAX_NOTIFICATION_BYTES) {
                parsePdu(pdu) as? NotificationInd
            } else {
                null
            }
        return parsed?.let(::notificationOf)
    }

    fun parseRetrieved(pdu: ByteArray): RetrievedMms? {
        val parsed =
            if (pdu.isNotEmpty() && pdu.size <= MAX_RETRIEVED_BYTES) {
                parsePdu(pdu) as? RetrieveConf
            } else {
                null
            }
        val valid = parsed != null && parsed.retrieveStatus == PduHeaders.RETRIEVE_STATUS_OK
        return if (valid) retrievedOf(requireNotNull(parsed)) else null
    }

    private fun notificationOf(ind: NotificationInd): MmsNotification? {
        val location =
            ind.contentLocation
                ?.let(::mmsAscii)
                .orEmpty()
                .trim()
        return if (location.isEmpty()) {
            null
        } else {
            MmsNotification(
                locationUrl = location,
                transactionId = ind.transactionId?.mmsHex().orEmpty(),
                from =
                    ind.from
                        ?.string
                        ?.trim()
                        .orEmpty(),
                subject =
                    ind.subject
                        ?.string
                        .orEmpty()
                        .trim(),
                messageClass =
                    ind.messageClass
                        ?.let(::mmsAscii)
                        .orEmpty()
                        .trim(),
                messageSizeBytes = ind.messageSize.coerceAtLeast(0),
                expiresAtMillis = ind.expiry.takeIf { it > 0 }?.times(MILLIS_PER_SECOND),
            )
        }
    }

    private fun retrievedOf(rc: RetrieveConf): RetrievedMms =
        RetrievedMms(
            from =
                rc.from
                    ?.string
                    ?.trim()
                    .orEmpty(),
            to = addressesOf(rc.to),
            cc = addressesOf(rc.cc),
            subject =
                rc.subject
                    ?.string
                    .orEmpty()
                    .trim(),
            dateSeconds = rc.date.takeIf { it > 0 } ?: 0,
            messageId =
                rc.messageId
                    ?.let(::mmsAscii)
                    .orEmpty()
                    .trim(),
            transactionId = rc.transactionId?.mmsHex().orEmpty(),
            contentType =
                rc.contentType
                    ?.let(::mmsAscii)
                    .orEmpty()
                    .trim()
                    .lowercase(),
            messageClass =
                rc.messageClass
                    ?.let(::mmsAscii)
                    .orEmpty()
                    .trim(),
            parts = partsOf(rc.body),
        )

    private fun addressesOf(values: Array<EncodedStringValue>?): List<String> =
        values.orEmpty().mapNotNull { value -> value?.string?.trim()?.takeIf { it.isNotEmpty() } }

    private fun partsOf(body: PduBody?): List<MmsPartData> {
        if (body == null) return emptyList()
        val parts = mutableListOf<MmsPartData>()
        for (index in 0 until body.partsNum) {
            body.getPart(index)?.let(::mmsPartOf)?.let(parts::add)
        }
        return parts
    }

    private fun parsePdu(pdu: ByteArray): GenericPdu? = runCatching { PduParser(pdu, true).parse() }.getOrNull()

    private companion object {
        const val MAX_NOTIFICATION_BYTES = 64 * 1024
        const val MAX_RETRIEVED_BYTES = 8 * 1024 * 1024
        const val MILLIS_PER_SECOND = 1000L
    }
}
