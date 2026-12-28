package com.m4isper.messagesapp.data.sms

import android.content.ContentUris
import android.net.Uri

/**
 * Адреса системного Telephony-провайдера. Константы строковые, а не из
 * `Telephony.*Columns`: провайдер стабилен десятилетиями, а часть констант
 * в SDK помечена @hide или появлялась с задержкой.
 */
internal object SmsUris {
    val SMS: Uri = Uri.parse("content://sms")
    val MMS: Uri = Uri.parse("content://mms")
    val MMS_PART: Uri = Uri.parse("content://mms/part")
    val CONVERSATIONS: Uri = Uri.parse("content://mms-sms/conversations")
    val CANONICAL_ADDRESSES: Uri = Uri.parse("content://mms-sms/canonical-addresses")

    fun thread(threadId: Long): Uri = ContentUris.withAppendedId(CONVERSATIONS, threadId)

    fun mmsAddr(mmsId: Long): Uri = Uri.parse("content://mms/$mmsId/addr")
}

internal object SmsColumns {
    const val ID = "_id"
    const val THREAD_ID = "thread_id"
    const val ADDRESS = "address"
    const val BODY = "body"
    const val DATE = "date"
    const val DATE_SENT = "date_sent"
    const val TYPE = "type"
    const val READ = "read"
    const val SEEN = "seen"
    const val STATUS = "status"
    const val SUB_ID = "sub_id"

    const val MESSAGE_COUNT = "message_count"
    const val SNIPPET = "snippet"
    const val RECIPIENT_IDS = "recipient_ids"

    const val MMS_MESSAGE_BOX = "msg_box"
    const val MMS_SUBJECT = "sub"
    const val CANONICAL_ID = "_id"
    const val CANONICAL_ADDRESS = "address"

    // Telephony.TextBasedSmsColumns
    const val TYPE_INBOX = 1
    const val TYPE_SENT = 2
    const val TYPE_DRAFT = 3
    const val TYPE_OUTBOX = 4
    const val TYPE_FAILED = 5
    const val TYPE_QUEUED = 6

    const val STATUS_NONE = -1
    const val STATUS_PENDING = 32
    const val STATUS_FAILED = 64

    // Telephony.BaseMmsColumns.MESSAGE_BOX_*
    const val MMS_BOX_INBOX = 1
    const val MMS_BOX_SENT = 2
    const val MMS_BOX_DRAFTS = 3
    const val MMS_BOX_OUTBOX = 4
    const val MMS_BOX_FAILED = 5
}
