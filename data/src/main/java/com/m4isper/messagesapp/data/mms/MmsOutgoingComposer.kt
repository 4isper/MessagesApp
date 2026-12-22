package com.m4isper.messagesapp.data.mms

import android.content.Context
import com.m4isper.messagesapp.data.mmslib.pdu.CharacterSets
import com.m4isper.messagesapp.data.mmslib.pdu.EncodedStringValue
import com.m4isper.messagesapp.data.mmslib.pdu.PduBody
import com.m4isper.messagesapp.data.mmslib.pdu.PduComposer
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.mmslib.pdu.PduPart
import com.m4isper.messagesapp.data.mmslib.pdu.SendReq
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsPartData
import com.m4isper.messagesapp.domain.model.OutgoingMms
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Собранная исходящая MMS: байты M-Send.req и части для строки outbox в провайдере. */
data class ComposedMms(
    val pdu: ByteArray,
    val parts: List<MmsPartData>,
    val contentType: String,
    val payloadSizeBytes: Long,
)

/**
 * Сборка исходящей MMS (M-Send.req) вендоренным AOSP-композером: SMIL, текст
 * и вложения. Получатель уже проверен доменом; пустой адрес сюда не попадает.
 */
@Inject
@SingleIn(AppScope::class)
class MmsOutgoingComposer(
    private val context: Context,
) {
    fun compose(
        mms: OutgoingMms,
        transactionId: String,
        dateSeconds: Long,
    ): ComposedMms? {
        val addresses =
            mms.addresses
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        val hasContent = mms.body.isNotEmpty() || mms.subject.isNotBlank() || mms.attachments.isNotEmpty()
        if (addresses.isEmpty() || !hasContent) return null
        val parts = partsOf(mms)
        val pdu = runCatching { composePdu(mms, addresses, parts, transactionId, dateSeconds) }.getOrNull()
        val valid = pdu != null && pdu.size in 1..MAX_OUTGOING_PDU_BYTES
        return if (valid) {
            ComposedMms(
                pdu = requireNotNull(pdu),
                parts = parts,
                contentType = MULTIPART_RELATED,
                payloadSizeBytes = mmsPayloadSize(parts),
            )
        } else {
            null
        }
    }

    private fun composePdu(
        mms: OutgoingMms,
        addresses: List<String>,
        parts: List<MmsPartData>,
        transactionId: String,
        dateSeconds: Long,
    ): ByteArray? {
        val request =
            SendReq().apply {
                setTransactionId(transactionId.toByteArray(Charsets.UTF_8))
                setDate(dateSeconds)
                setMessageClass(PduHeaders.MESSAGE_CLASS_PERSONAL_STR.toByteArray(Charsets.UTF_8))
                addresses.forEach { address -> addTo(EncodedStringValue(address)) }
                if (mms.subject.isNotBlank()) setSubject(EncodedStringValue(mms.subject.trim()))
                setDeliveryReport(PduHeaders.VALUE_YES)
                setReadReport(PduHeaders.VALUE_YES)
            }
        val body = PduBody()
        parts.forEach { part -> body.addPart(pduPartOf(part)) }
        request.setBody(body)
        return PduComposer(context, request).make()
    }

    private fun partsOf(mms: OutgoingMms): List<MmsPartData> {
        val hasText = mms.body.isNotEmpty()
        val locations = mms.attachments.mapIndexed(::locationOf)
        val parts = mutableListOf<MmsPartData>()
        if (mms.attachments.isNotEmpty()) {
            parts +=
                MmsPartData(
                    contentType = MMS_SMIL_TYPE,
                    contentId = SMIL_CONTENT_ID,
                    contentLocation = SMIL_LOCATION,
                    text = smilOf(hasText, mms.attachments, locations),
                )
        }
        if (hasText) {
            parts += MmsPartData(contentType = MMS_TEXT_PLAIN, contentLocation = TEXT_LOCATION, text = mms.body)
        }
        mms.attachments.forEachIndexed { index, attachment ->
            parts +=
                MmsPartData(
                    contentType = normalizeMmsContentType(attachment.contentType),
                    fileName = attachment.fileName.trim().ifEmpty { locations[index] },
                    contentLocation = locations[index],
                    data = attachment.data,
                )
        }
        return parts
    }

    private fun locationOf(
        index: Int,
        attachment: MmsAttachmentDraft,
    ): String {
        val prefix = if (attachment.isImage) "image" else "file"
        val extension = extensionOf(attachment)
        return "${prefix}_$index.$extension"
    }

    private fun extensionOf(attachment: MmsAttachmentDraft): String {
        val byType = EXTENSIONS[normalizeMmsContentType(attachment.contentType)]
        if (byType != null) return byType
        val fromName =
            attachment.fileName
                .substringAfterLast('.', "")
                .lowercase()
                .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' }
        return fromName.takeIf { it.length in 1..MAX_EXTENSION_LENGTH } ?: FALLBACK_EXTENSION
    }

    private fun smilOf(
        hasText: Boolean,
        attachments: List<MmsAttachmentDraft>,
        locations: List<String>,
    ): String =
        buildString {
            append(SMIL_OPEN)
            if (hasText) append("<text src=\"$TEXT_LOCATION\" />")
            attachments.forEachIndexed { index, attachment ->
                val tag = if (attachment.isImage) "img" else "ref"
                append("<$tag src=\"${locations[index]}\" />")
            }
            append(SMIL_CLOSE)
        }

    private fun pduPartOf(part: MmsPartData): PduPart =
        PduPart().apply {
            contentType = part.contentType.toByteArray(Charsets.UTF_8)
            if (part.fileName.isNotBlank()) name = part.fileName.toByteArray(Charsets.UTF_8)
            if (part.contentLocation.isNotBlank()) {
                contentLocation = part.contentLocation.toByteArray(Charsets.UTF_8)
            }
            if (part.contentId.isNotBlank()) contentId = part.contentId.toByteArray(Charsets.UTF_8)
            if (part.text != null) {
                data = part.text!!.toByteArray(Charsets.UTF_8)
                charset = CharacterSets.UTF_8
            } else {
                data = part.data
            }
        }

    private companion object {
        const val MULTIPART_RELATED = "application/vnd.wap.multipart.related"
        const val SMIL_CONTENT_ID = "smil"
        const val SMIL_LOCATION = "smil.xml"
        const val TEXT_LOCATION = "text.txt"
        const val SMIL_OPEN = "<smil><body><par dur=\"5000ms\">"
        const val SMIL_CLOSE = "</par></body></smil>"
        const val MAX_OUTGOING_PDU_BYTES = 8 * 1024 * 1024
        const val MAX_EXTENSION_LENGTH = 5
        const val FALLBACK_EXTENSION = "bin"

        val EXTENSIONS =
            mapOf(
                "image/jpeg" to "jpg",
                "image/png" to "png",
                "image/gif" to "gif",
                "image/webp" to "webp",
                "image/bmp" to "bmp",
                "image/heic" to "heic",
                "image/heif" to "heif",
                "video/mp4" to "mp4",
                "audio/mpeg" to "mp3",
                "audio/ogg" to "ogg",
                "audio/amr" to "amr",
                "application/pdf" to "pdf",
                "text/vcard" to "vcf",
                "text/x-vcard" to "vcf",
            )
    }
}
