package com.m4isper.messagesapp.data.mms

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import android.util.Log
import com.m4isper.messagesapp.data.mmslib.ContentType
import com.m4isper.messagesapp.data.mmslib.pdu.CharacterSets
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.domain.model.DownloadedMms
import com.m4isper.messagesapp.domain.model.RetrievedMms
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Сохраняет разобранную входящую MMS в системный Telephony-провайдер так,
 * как это делает AOSP PduPersister: строка в `mms`, адреса в `mms/<id>/addr`,
 * части в `mms/<id>/part`. Текст кладётся в колонку `text`, бинарные части —
 * в файлы, которые провайдер сам создаёт в своём `app_parts` (через openOutputStream).
 */
@Inject
@SingleIn(AppScope::class)
class MmsPersistenceDataSource(
    private val context: Context,
) {
    private val writer = MmsProviderWriter(context)

    fun persist(
        mms: RetrievedMms,
        subscriptionId: Int?,
        fallbackFrom: String,
        fallbackSubject: String,
    ): DownloadedMms? {
        val sender = mms.from.trim().ifBlank { fallbackFrom.trim() }
        val subject = mms.subject.ifBlank { fallbackSubject }.trim()
        val threadId = if (sender.isEmpty()) INVALID_ID else threadIdFor(sender, mms)
        val mmsId = if (threadId > 0) insertMainRow(mms, subject, threadId, subscriptionId) else null
        return if (mmsId == null) null else finishPersist(mms, mmsId, threadId, sender, subject, subscriptionId)
    }

    private fun finishPersist(
        mms: RetrievedMms,
        mmsId: Long,
        threadId: Long,
        sender: String,
        subject: String,
        subscriptionId: Int?,
    ): DownloadedMms? {
        val outcome =
            runCatching {
                insertAddresses(mmsId, sender, mms)
                mms.parts.forEach { part -> writer.insertPart(mmsId, part) }
                DownloadedMms(
                    mmsId = mmsId,
                    threadId = threadId,
                    sender = sender,
                    subject = subject,
                    body = mmsBodyOf(mms.parts),
                    subscriptionId = subscriptionId,
                )
            }
        outcome.onFailure { error ->
            Log.w(TAG, "Failed to persist MMS $mmsId", error)
            writer.deleteMessage(mmsId)
        }
        return outcome.getOrNull()
    }

    private fun threadIdFor(
        sender: String,
        mms: RetrievedMms,
    ): Long {
        val recipients = linkedSetOf(sender)
        // Как в AOSP: при одном адресе в TO/CC это наш собственный номер — не делаем из него группу.
        if (mms.to.size + mms.cc.size > 1) {
            (mms.to + mms.cc).map { it.trim() }.filter { it.isNotEmpty() }.forEach(recipients::add)
        }
        return Telephony.Threads.getOrCreateThreadId(context, recipients)
    }

    private fun insertMainRow(
        mms: RetrievedMms,
        subject: String,
        threadId: Long,
        subscriptionId: Int?,
    ): Long? {
        val values =
            ContentValues().apply {
                put(Telephony.Mms.MESSAGE_BOX, Telephony.Mms.MESSAGE_BOX_INBOX)
                put(Telephony.Mms.DATE, mms.dateSeconds.takeIf { it > 0 } ?: currentEpochSeconds())
                put(Telephony.Mms.READ, 0)
                put(Telephony.Mms.SEEN, 0)
                put(Telephony.Mms.THREAD_ID, threadId)
                put(Telephony.Mms.SUBJECT, subject)
                put(Telephony.Mms.SUBJECT_CHARSET, CharacterSets.UTF_8)
                put(Telephony.Mms.CONTENT_TYPE, mms.contentType.ifBlank { ContentType.MMS_MULTIPART_RELATED })
                put(Telephony.Mms.MESSAGE_TYPE, PduHeaders.MESSAGE_TYPE_RETRIEVE_CONF)
                put(Telephony.Mms.MESSAGE_SIZE, mmsPayloadSize(mms.parts))
                put(Telephony.Mms.TEXT_ONLY, if (isMmsTextOnly(mms.parts)) 1 else 0)
                if (mms.messageId.isNotEmpty()) put(Telephony.Mms.MESSAGE_ID, mms.messageId)
                if (mms.transactionId.isNotEmpty()) put(Telephony.Mms.TRANSACTION_ID, mms.transactionId)
                if (mms.messageClass.isNotEmpty()) put(Telephony.Mms.MESSAGE_CLASS, mms.messageClass)
                if (subscriptionId != null && subscriptionId >= 0) {
                    put(Telephony.Mms.SUBSCRIPTION_ID, subscriptionId)
                }
            }
        return writer.insertMainRow(values)
    }

    private fun insertAddresses(
        mmsId: Long,
        sender: String,
        mms: RetrievedMms,
    ) {
        writer.insertAddress(mmsId, sender, PduHeaders.FROM)
        mms.to.forEach { address -> writer.insertAddress(mmsId, address, PduHeaders.TO) }
        mms.cc.forEach { address -> writer.insertAddress(mmsId, address, PduHeaders.CC) }
    }

    private companion object {
        const val TAG = "MmsPersistence"
        const val INVALID_ID = -1L
    }
}
