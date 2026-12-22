package com.m4isper.messagesapp.data.mms

import android.content.Context
import com.m4isper.messagesapp.data.mmslib.pdu.DeliveryInd
import com.m4isper.messagesapp.data.mmslib.pdu.EncodedStringValue
import com.m4isper.messagesapp.data.mmslib.pdu.NotificationInd
import com.m4isper.messagesapp.data.mmslib.pdu.PduBody
import com.m4isper.messagesapp.data.mmslib.pdu.PduComposer
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.mmslib.pdu.PduPart
import com.m4isper.messagesapp.data.mmslib.pdu.ReadOrigInd
import com.m4isper.messagesapp.data.mmslib.pdu.SendReq

/** Тестовые MMS PDU, собранные вендоренным AOSP-композером. */
internal object MmsFixtures {
    const val SENDER = "+79990001122"
    const val RECIPIENT = "+79990009999"
    const val LOCATION = "http://mmsc.example/mms/42"
    const val TRANSACTION_ID = "TXN-42"
    const val SUBJECT = "Тема MMS"
    const val TEXT = "Привет из MMS"

    /** Настоящий крошечный JPEG (1×1), чтобы вложение можно было открыть и отрисовать. */
    val IMAGE_BYTES: ByteArray =
        java.util.Base64
            .getDecoder()
            .decode(
                "/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0a" +
                    "HBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAA" +
                    "AAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AVN//2Q==",
            )
    const val IMAGE_NAME = "photo.jpg"
    const val SMIL_TEXT = "<smil><body><text src=\"text.txt\"/></body></smil>"
    const val DATE_SECONDS = 1_700_000_000L
    const val EXPIRY_SECONDS = 3600L
    const val MESSAGE_SIZE = 2048L

    fun notificationPdu(context: Context): ByteArray {
        val ind = NotificationInd()
        ind.setTransactionId(TRANSACTION_ID.toByteArray())
        ind.setMmsVersion(PduHeaders.CURRENT_MMS_VERSION)
        ind.setFrom(EncodedStringValue(SENDER))
        ind.setSubject(EncodedStringValue(SUBJECT))
        ind.setMessageClass("personal".toByteArray())
        ind.setMessageSize(MESSAGE_SIZE)
        ind.setExpiry(EXPIRY_SECONDS)
        ind.setContentLocation(LOCATION.toByteArray())
        return requireNotNull(PduComposer(context, ind).make())
    }

    /** M-Retrieve.conf: композер умеет только исходящие SendReq, поэтому меняем тип PDU на 0x84. */
    fun retrievedPdu(
        context: Context,
        withImage: Boolean = true,
    ): ByteArray {
        val req = SendReq()
        req.setFrom(EncodedStringValue(SENDER))
        req.setSubject(EncodedStringValue(SUBJECT))
        req.setDate(DATE_SECONDS)
        req.addTo(EncodedStringValue(RECIPIENT))
        val body = PduBody()
        body.addPart(smilPart())
        body.addPart(textPart())
        if (withImage) body.addPart(imagePart())
        req.setBody(body)
        val pdu = requireNotNull(PduComposer(context, req).make())
        check(pdu.size > 1 && (pdu[1].toInt() and BYTE_MASK) == PduHeaders.MESSAGE_TYPE_SEND_REQ)
        pdu[1] = PduHeaders.MESSAGE_TYPE_RETRIEVE_CONF.toByte()
        return pdu
    }

    /** M-Delivery.ind: отчёт о доставке отправленной MMS (по умолчанию — retrieved). */
    fun deliveryReportPdu(
        context: Context,
        messageId: String = "MSG-1",
        to: String = RECIPIENT,
        status: Int = PduHeaders.STATUS_RETRIEVED,
        dateSeconds: Long = DATE_SECONDS,
    ): ByteArray {
        val ind = DeliveryInd()
        ind.setMessageId(messageId.toByteArray())
        ind.setDate(dateSeconds)
        ind.setStatus(status)
        ind.setTo(arrayOf(EncodedStringValue(to)))
        return requireNotNull(PduComposer(context, ind).make())
    }

    /** M-Read-Orig.ind: отчёт о прочтении отправленной MMS (по умолчанию — read). */
    fun readReportPdu(
        context: Context,
        messageId: String = "MSG-1",
        from: String = SENDER,
        to: String = RECIPIENT,
        readStatus: Int = PduHeaders.READ_STATUS_READ,
        dateSeconds: Long = DATE_SECONDS,
    ): ByteArray {
        val ind = ReadOrigInd()
        ind.setMessageId(messageId.toByteArray())
        ind.setFrom(EncodedStringValue(from))
        ind.setTo(arrayOf(EncodedStringValue(to)))
        ind.setDate(dateSeconds)
        ind.setReadStatus(readStatus)
        return requireNotNull(PduComposer(context, ind).make())
    }

    private const val BYTE_MASK = 0xFF

    private fun smilPart(): PduPart =
        PduPart().apply {
            contentType = "application/smil".toByteArray()
            contentLocation = "smil.xml".toByteArray()
            data = SMIL_TEXT.toByteArray()
        }

    private fun textPart(): PduPart =
        PduPart().apply {
            contentType = "text/plain".toByteArray()
            contentLocation = "text.txt".toByteArray()
            data = TEXT.toByteArray()
        }

    private fun imagePart(): PduPart =
        PduPart().apply {
            contentType = "image/jpeg".toByteArray()
            filename = IMAGE_NAME.toByteArray()
            contentId = "img0".toByteArray()
            data = IMAGE_BYTES
        }
}
