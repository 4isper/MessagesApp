package com.m4isper.messagesapp.data.mms

import com.m4isper.messagesapp.data.mmslib.pdu.PduBody
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.mmslib.pdu.PduParser
import com.m4isper.messagesapp.data.mmslib.pdu.SendReq
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.OutgoingMms
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MmsOutgoingComposerTest {
    private val context = RuntimeEnvironment.getApplication()
    private val composer = MmsOutgoingComposer(context)

    private fun imageAttachment() =
        MmsAttachmentDraft(
            contentType = "image/jpeg",
            fileName = MmsFixtures.IMAGE_NAME,
            data = MmsFixtures.IMAGE_BYTES,
        )

    private fun parse(pdu: ByteArray): SendReq {
        val parsed = PduParser(pdu, true).parse()
        assertTrue("PDU must parse as SendReq", parsed is SendReq)
        return parsed as SendReq
    }

    private fun PduBody.partTypes(): List<String> =
        (0 until partsNum).map { index -> String(requireNotNull(getPart(index)).contentType) }

    @Test
    fun `text with image is composed into send request with smil and parts`() {
        val composed =
            requireNotNull(
                composer.compose(
                    OutgoingMms(
                        addresses = listOf(MmsFixtures.RECIPIENT),
                        body = MmsFixtures.TEXT,
                        subject = MmsFixtures.SUBJECT,
                        attachments = listOf(imageAttachment()),
                    ),
                    transactionId = "T-test-1",
                    dateSeconds = MmsFixtures.DATE_SECONDS,
                ),
            )

        assertTrue(composed.pdu.isNotEmpty())
        assertEquals("application/vnd.wap.multipart.related", composed.contentType)
        assertEquals(3, composed.parts.size)
        assertEquals(listOf("application/smil", "text/plain", "image/jpeg"), composed.parts.map { it.contentType })

        val request = parse(composed.pdu)
        assertEquals(PduHeaders.MESSAGE_TYPE_SEND_REQ, request.messageType)
        assertEquals("T-test-1", String(requireNotNull(request.transactionId)))
        assertEquals(MmsFixtures.DATE_SECONDS, request.date)
        assertEquals("personal", String(requireNotNull(request.messageClass)))
        assertEquals(MmsFixtures.SUBJECT, request.subject?.string)
        assertEquals(listOf(MmsFixtures.RECIPIENT), request.to?.map { it.string })
        assertEquals(PduHeaders.VALUE_YES, request.getDeliveryReport())
        assertEquals(PduHeaders.VALUE_YES, request.getReadReport())
        assertEquals("smil.xml", composed.parts[0].contentLocation)

        val body = requireNotNull(request.body)
        assertEquals(listOf("application/smil", "text/plain", "image/jpeg"), body.partTypes())
        val smil = body.getPart(0)
        assertEquals("smil.xml", String(requireNotNull(smil.contentLocation)))
        val smilText = String(requireNotNull(smil.data))
        assertTrue(smilText.contains("text.txt"))
        assertTrue(smilText.contains("image_0.jpg"))
        val text = body.getPart(1)
        assertEquals("text.txt", String(requireNotNull(text.contentLocation)))
        assertEquals(MmsFixtures.TEXT, String(requireNotNull(text.data)))
        val image = body.getPart(2)
        assertEquals(MmsFixtures.IMAGE_NAME, String(requireNotNull(image.name)))
        assertEquals("image_0.jpg", String(requireNotNull(image.contentLocation)))
        assertArrayEquals(MmsFixtures.IMAGE_BYTES, image.data)
    }

    @Test
    fun `attachment without text has no text part and smil references only the file`() {
        val pdf = MmsAttachmentDraft("application/pdf", "doc.pdf", byteArrayOf(1, 2, 3, 4))
        val composed =
            requireNotNull(
                composer.compose(
                    OutgoingMms(addresses = listOf(MmsFixtures.RECIPIENT), attachments = listOf(pdf)),
                    transactionId = "T-test-2",
                    dateSeconds = 10L,
                ),
            )

        assertEquals(listOf("application/smil", "application/pdf"), composed.parts.map { it.contentType })
        val body = requireNotNull(parse(composed.pdu).body)
        assertEquals(listOf("application/smil", "application/pdf"), body.partTypes())
        val smilText = String(requireNotNull(body.getPart(0).data))
        assertTrue(smilText.contains("file_0.pdf"))
        assertTrue(!smilText.contains("text.txt"))
        val file = body.getPart(1)
        assertEquals("doc.pdf", String(requireNotNull(file.name)))
        assertEquals("file_0.pdf", String(requireNotNull(file.contentLocation)))
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), file.data)
    }

    @Test
    fun `image extension is normalized for legacy jpg type and non ascii names survive`() {
        val legacy = MmsAttachmentDraft("image/jpg", "фото.jpg", byteArrayOf(9, 8, 7))
        val composed =
            requireNotNull(
                composer.compose(
                    OutgoingMms(addresses = listOf(MmsFixtures.RECIPIENT), attachments = listOf(legacy)),
                    transactionId = "T-test-3",
                    dateSeconds = 20L,
                ),
            )

        assertEquals("image/jpeg", composed.parts[1].contentType)
        assertEquals("image_0.jpg", composed.parts[1].contentLocation)
        val file = requireNotNull(parse(composed.pdu).body?.getPart(1))
        assertEquals("фото.jpg", String(requireNotNull(file.name)))
    }

    @Test
    fun `group mms addresses every recipient in a single send request`() {
        val second = "+79990008888"
        val composed =
            requireNotNull(
                composer.compose(
                    OutgoingMms(
                        addresses = listOf(MmsFixtures.RECIPIENT, second, MmsFixtures.RECIPIENT),
                        body = "Всем привет",
                    ),
                    transactionId = "T-group",
                    dateSeconds = 40L,
                ),
            )

        assertEquals(listOf(MmsFixtures.RECIPIENT, second), parse(composed.pdu).to?.map { it.string })
    }

    @Test
    fun `subject only message composes a request without body parts`() {
        val composed =
            requireNotNull(
                composer.compose(
                    OutgoingMms(addresses = listOf(MmsFixtures.RECIPIENT), subject = MmsFixtures.SUBJECT),
                    transactionId = "T-subject",
                    dateSeconds = 50L,
                ),
            )

        assertTrue(composed.parts.isEmpty())
        val request = parse(composed.pdu)
        assertEquals(MmsFixtures.SUBJECT, request.subject?.string)
        assertEquals(0, request.body?.partsNum ?: 0)
    }

    @Test
    fun `empty content or empty recipients are rejected`() {
        assertNull(
            composer.compose(
                OutgoingMms(addresses = listOf(MmsFixtures.RECIPIENT)),
                transactionId = "T-empty",
                dateSeconds = 60L,
            ),
        )
        assertNull(
            composer.compose(
                OutgoingMms(addresses = emptyList(), body = MmsFixtures.TEXT),
                transactionId = "T-no-to",
                dateSeconds = 60L,
            ),
        )
    }

    @Test
    fun `blank address prevents composing a send request`() {
        val composed =
            composer.compose(
                OutgoingMms(addresses = listOf(" "), body = MmsFixtures.TEXT),
                transactionId = "T-test-4",
                dateSeconds = 30L,
            )

        assertNull(composed)
    }
}
