package com.m4isper.messagesapp.data.mms

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import com.m4isper.messagesapp.data.mmslib.pdu.CharacterSets
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders

/**
 * Строка outbox в системном провайдере: приложение ведёт её до итога отправки,
 * чтобы переписка сразу показывала «отправляется» и сохраняла вложения для повтора.
 */
internal class MmsOutboxStore(
    private val context: Context,
) {
    private val writer = MmsProviderWriter(context)

    fun threadIdFor(addresses: List<String>): Long? {
        if (addresses.isEmpty()) return null
        return runCatching { Telephony.Threads.getOrCreateThreadId(context, addresses.toSet()) }
            .getOrNull()
            ?.takeIf { it > 0 }
    }

    /** Вставляет строку outbox с адресами, темой и частями; при сбое удаляет начатую строку. */
    fun insertOutbox(
        composed: ComposedMms,
        threadId: Long,
        addresses: List<String>,
        subject: String,
        subscriptionId: Int?,
    ): Long {
        val mmsId =
            writer.insertMainRow(mainRowValues(composed, threadId, subject, subscriptionId))
                ?: throw IllegalStateException("MMS provider returned no row for outbox message")
        runCatching {
            addresses.forEach { address -> writer.insertAddress(mmsId, address, PduHeaders.TO) }
            composed.parts.forEach { part -> writer.insertPart(mmsId, part) }
        }.onFailure { writer.deleteMessage(mmsId) }.getOrThrow()
        return mmsId
    }

    fun readBox(mmsId: Long): Int? = runCatching { writer.readBox(mmsId) }.getOrNull()

    fun updateBox(
        mmsId: Long,
        box: Int,
    ): Int = writer.updateMessage(mmsId, boxValues(box))

    fun deleteRow(mmsId: Long) {
        writer.deleteMessage(mmsId)
    }

    private fun mainRowValues(
        composed: ComposedMms,
        threadId: Long,
        subject: String,
        subscriptionId: Int?,
    ): ContentValues =
        ContentValues().apply {
            put(Telephony.Mms.MESSAGE_BOX, Telephony.Mms.MESSAGE_BOX_OUTBOX)
            put(Telephony.Mms.THREAD_ID, threadId)
            put(Telephony.Mms.DATE, currentEpochSeconds())
            put(Telephony.Mms.READ, 1)
            put(Telephony.Mms.SEEN, 1)
            put(Telephony.Mms.SUBJECT, subject)
            put(Telephony.Mms.SUBJECT_CHARSET, CharacterSets.UTF_8)
            put(Telephony.Mms.CONTENT_TYPE, composed.contentType)
            put(Telephony.Mms.MESSAGE_TYPE, PduHeaders.MESSAGE_TYPE_SEND_REQ)
            put(Telephony.Mms.MESSAGE_SIZE, composed.payloadSizeBytes.toInt())
            put(Telephony.Mms.TEXT_ONLY, 0)
            put(Telephony.Mms.CREATOR, context.packageName)
            if (subscriptionId != null && subscriptionId >= 0) {
                put(Telephony.Mms.SUBSCRIPTION_ID, subscriptionId)
            }
        }

    private fun boxValues(box: Int): ContentValues = ContentValues().apply { put(Telephony.Mms.MESSAGE_BOX, box) }
}
