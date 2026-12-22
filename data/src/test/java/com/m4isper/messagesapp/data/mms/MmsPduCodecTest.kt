package com.m4isper.messagesapp.data.mms

import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.domain.model.MmsPartData
import com.m4isper.messagesapp.domain.model.MmsReportKind
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MmsPduCodecTest {
    private val context = RuntimeEnvironment.getApplication()
    private val codec = MmsPduCodec()

    @Test
    fun `wap push notification is parsed into domain model`() {
        val before = System.currentTimeMillis()
        val notification = requireNotNull(codec.parseNotification(MmsFixtures.notificationPdu(context)))
        val after = System.currentTimeMillis()

        assertEquals(MmsFixtures.LOCATION, notification.locationUrl)
        assertEquals("54584e2d3432", notification.transactionId)
        assertEquals(MmsFixtures.SENDER, notification.from)
        assertEquals(MmsFixtures.SUBJECT, notification.subject)
        assertEquals("personal", notification.messageClass)
        assertEquals(MmsFixtures.MESSAGE_SIZE, notification.messageSizeBytes)
        val expires = requireNotNull(notification.expiresAtMillis)
        val delta = MmsFixtures.EXPIRY_SECONDS * 1000L
        // Parser переводит относительный срок в секунды epoch, поэтому допускаем округление до секунды.
        assertTrue(expires in (before + delta - 1000L)..(after + delta + 1000L))
    }

    @Test
    fun `retrieve confirmation is parsed with text smil and binary attachment`() {
        val mms = requireNotNull(codec.parseRetrieved(MmsFixtures.retrievedPdu(context)))

        assertEquals(MmsFixtures.SENDER, mms.from)
        assertEquals(listOf(MmsFixtures.RECIPIENT), mms.to)
        assertEquals(MmsFixtures.SUBJECT, mms.subject)
        assertEquals(MmsFixtures.DATE_SECONDS, mms.dateSeconds)
        assertEquals("application/vnd.wap.multipart.related", mms.contentType)
        assertEquals(3, mms.parts.size)
        val smil = mms.parts[0]
        assertEquals("application/smil", smil.contentType)
        assertEquals(MmsFixtures.SMIL_TEXT, smil.text)
        assertNull(smil.data)
        val text = mms.parts[1]
        assertEquals("text/plain", text.contentType)
        assertEquals(MmsFixtures.TEXT, text.text)
        assertNull(text.data)
        val image = mms.parts[2]
        assertEquals("image/jpeg", image.contentType)
        assertEquals(MmsFixtures.IMAGE_NAME, image.fileName)
        assertTrue(image.contentId.isNotBlank())
        assertArrayEquals(MmsFixtures.IMAGE_BYTES, image.data)
    }

    @Test
    fun `text only retrieve confirmation has no binary parts`() {
        val mms = requireNotNull(codec.parseRetrieved(MmsFixtures.retrievedPdu(context, withImage = false)))

        assertEquals(listOf("application/smil", "text/plain"), mms.parts.map(MmsPartData::contentType))
        assertTrue(mms.parts.all { it.data == null })
    }

    @Test
    fun `delivery report is parsed with message id address and date`() {
        val report = requireNotNull(codec.parseReport(MmsFixtures.deliveryReportPdu(context)))

        assertEquals(MmsReportKind.DELIVERY, report.kind)
        assertEquals("MSG-1", report.messageId)
        assertEquals(MmsFixtures.RECIPIENT, report.address)
        assertEquals(MmsFixtures.DATE_SECONDS, report.dateSeconds)
    }

    @Test
    fun `read report is parsed and non final statuses are ignored`() {
        val report = requireNotNull(codec.parseReport(MmsFixtures.readReportPdu(context)))

        assertEquals(MmsReportKind.READ, report.kind)
        assertEquals("MSG-1", report.messageId)
        assertEquals(MmsFixtures.SENDER, report.address)
        assertEquals(MmsFixtures.DATE_SECONDS, report.dateSeconds)
        assertNull(
            codec.parseReport(
                MmsFixtures.readReportPdu(context, readStatus = PduHeaders.READ_STATUS__DELETED_WITHOUT_BEING_READ),
            ),
        )
        assertNull(
            codec.parseReport(
                MmsFixtures.deliveryReportPdu(context, status = PduHeaders.STATUS_INDETERMINATE),
            ),
        )
    }

    @Test
    fun `report parser rejects notifications retrieves and garbage`() {
        assertNull(codec.parseReport(ByteArray(0)))
        assertNull(codec.parseReport(byteArrayOf(1, 2, 3, 4, 5)))
        assertNull(codec.parseReport(MmsFixtures.notificationPdu(context)))
        assertNull(codec.parseReport(MmsFixtures.retrievedPdu(context)))
    }

    @Test
    fun `garbage and wrong pdu types are rejected`() {
        assertNull(codec.parseNotification(ByteArray(0)))
        assertNull(codec.parseRetrieved(ByteArray(0)))
        assertNull(codec.parseNotification(byteArrayOf(1, 2, 3, 4, 5)))
        assertNull(codec.parseRetrieved(byteArrayOf(1, 2, 3, 4, 5)))
        // Уведомление — не RetrieveConf и наоборот.
        assertNull(codec.parseRetrieved(MmsFixtures.notificationPdu(context)))
        assertNull(codec.parseNotification(MmsFixtures.retrievedPdu(context)))
    }
}
