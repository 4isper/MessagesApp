package com.m4isper.messagesapp.domain.mms

import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft

/** Ограничения исходящей MMS: сколько вложений и байт можно уложить в одно сообщение. */
object MmsLimits {
    const val MAX_ATTACHMENTS = 10
    const val MAX_PAYLOAD_BYTES = 1024 * 1024

    /** Приблизительный размер тела MMS: текст в UTF-8 плюс все вложения. */
    fun payloadBytes(
        body: String,
        attachments: List<MmsAttachmentDraft>,
    ): Long =
        body.toByteArray(Charsets.UTF_8).size.toLong() +
            attachments.sumOf { attachment -> attachment.data.size.toLong() }

    fun fits(payloadBytes: Long): Boolean = payloadBytes <= MAX_PAYLOAD_BYTES
}
