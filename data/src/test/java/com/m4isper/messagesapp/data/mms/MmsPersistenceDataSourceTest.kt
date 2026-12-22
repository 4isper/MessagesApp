package com.m4isper.messagesapp.data.mms

import android.content.ContentValues
import android.net.Uri
import android.provider.Telephony
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.MmsPartData
import com.m4isper.messagesapp.domain.model.RetrievedMms
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class MmsPersistenceDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val persistence = MmsPersistenceDataSource(context)
    private val imageOutput = ByteArrayOutputStream()
    private var failImagePart = false

    @Before
    fun setUp() {
        provider.onQuery = { call ->
            if (call.uri.toString().startsWith("content://mms-sms/threadID")) {
                cursorOf(mapOf("_id" to 77L))
            } else {
                null
            }
        }
        provider.onInsert = { uri, _ ->
            when {
                uri.toString() == "content://mms" -> Uri.parse("content://mms/501")
                uri.toString() == "content://mms/501/addr" -> Uri.parse("content://mms/501/addr/1")
                uri.toString() == "content://mms/501/part" -> partUri()
                else -> null
            }
        }
        listOf(9001, 9002, 9003).forEach { id ->
            shadowOf(context.contentResolver).registerOutputStream(Uri.parse("content://mms/part/$id"), imageOutput)
        }
    }

    private var partCounter = 9000

    private fun partUri(): Uri? {
        partCounter++
        if (failImagePart && partCounter == 9003) return null
        return Uri.parse("content://mms/part/$partCounter")
    }

    private fun sampleMms(
        from: String = MmsFixtures.SENDER,
        parts: List<MmsPartData> = defaultParts(),
    ): RetrievedMms =
        RetrievedMms(
            from = from,
            to = listOf(MmsFixtures.RECIPIENT),
            subject = MmsFixtures.SUBJECT,
            dateSeconds = MmsFixtures.DATE_SECONDS,
            messageId = "MSG-1",
            transactionId = "54584e2d3432",
            contentType = "application/vnd.wap.multipart.related",
            messageClass = "personal",
            parts = parts,
        )

    private fun defaultParts(): List<MmsPartData> =
        listOf(
            MmsPartData("application/smil", contentLocation = "smil.xml", text = MmsFixtures.SMIL_TEXT),
            MmsPartData("text/plain", contentLocation = "text.txt", text = MmsFixtures.TEXT),
            MmsPartData(
                "image/jpeg",
                fileName = MmsFixtures.IMAGE_NAME,
                contentId = "img0",
                data = MmsFixtures.IMAGE_BYTES,
            ),
        )

    private fun mainRowValues(): ContentValues =
        provider.inserts
            .first { call -> call.uri.toString() == "content://mms" }
            .values
            .let { requireNotNull(it) }

    private fun insertsTo(uri: String): List<ContentValues> =
        provider.inserts.filter { call -> call.uri.toString() == uri }.mapNotNull { call -> call.values }

    @Test
    fun `incoming mms is persisted as inbox row with thread address and parts`() {
        val result =
            requireNotNull(
                persistence.persist(sampleMms(), subscriptionId = 5, fallbackFrom = "", fallbackSubject = ""),
            )

        assertEquals(501L, result.mmsId)
        assertEquals(77L, result.threadId)
        assertEquals(MmsFixtures.SENDER, result.sender)
        assertEquals(MmsFixtures.SUBJECT, result.subject)
        assertEquals(MmsFixtures.TEXT, result.body)
        assertEquals(5, result.subscriptionId)

        val threadQuery = provider.queries.first { it.uri.toString().startsWith("content://mms-sms/threadID") }
        assertTrue(
            threadQuery.uri
                .getQueryParameter("recipient")
                .orEmpty()
                .contains("9990001122"),
        )

        val main = mainRowValues()
        assertEquals(Telephony.Mms.MESSAGE_BOX_INBOX, main.getAsInteger(Telephony.Mms.MESSAGE_BOX))
        assertEquals(77L, main.getAsLong(Telephony.Mms.THREAD_ID))
        assertEquals(MmsFixtures.SUBJECT, main.getAsString(Telephony.Mms.SUBJECT))
        assertEquals(MmsFixtures.DATE_SECONDS, main.getAsLong(Telephony.Mms.DATE))
        assertEquals(0, main.getAsInteger(Telephony.Mms.READ))
        assertEquals(0, main.getAsInteger(Telephony.Mms.SEEN))
        assertEquals(PduHeaders.MESSAGE_TYPE_RETRIEVE_CONF, main.getAsInteger(Telephony.Mms.MESSAGE_TYPE))
        assertEquals("application/vnd.wap.multipart.related", main.getAsString(Telephony.Mms.CONTENT_TYPE))
        assertEquals("MSG-1", main.getAsString(Telephony.Mms.MESSAGE_ID))
        assertEquals(0, main.getAsInteger(Telephony.Mms.TEXT_ONLY))
        assertEquals(5, main.getAsInteger(Telephony.Mms.SUBSCRIPTION_ID))
        assertFalse(main.containsKey(Telephony.Mms.Part._DATA))

        val addresses = insertsTo("content://mms/501/addr")
        assertEquals(2, addresses.size)
        assertEquals(MmsFixtures.SENDER, addresses[0].getAsString(Telephony.Mms.Addr.ADDRESS))
        assertEquals(PduHeaders.FROM, addresses[0].getAsInteger(Telephony.Mms.Addr.TYPE))
        assertEquals(MmsFixtures.RECIPIENT, addresses[1].getAsString(Telephony.Mms.Addr.ADDRESS))
        assertEquals(PduHeaders.TO, addresses[1].getAsInteger(Telephony.Mms.Addr.TYPE))

        val parts = insertsTo("content://mms/501/part")
        assertEquals(3, parts.size)
        assertEquals("application/smil", parts[0].getAsString(Telephony.Mms.Part.CONTENT_TYPE))
        assertEquals(MmsFixtures.SMIL_TEXT, parts[0].getAsString(Telephony.Mms.Part.TEXT))
        assertEquals("text/plain", parts[1].getAsString(Telephony.Mms.Part.CONTENT_TYPE))
        assertEquals(MmsFixtures.TEXT, parts[1].getAsString(Telephony.Mms.Part.TEXT))
        assertEquals("image/jpeg", parts[2].getAsString(Telephony.Mms.Part.CONTENT_TYPE))
        assertEquals(MmsFixtures.IMAGE_NAME, parts[2].getAsString(Telephony.Mms.Part.NAME))
        assertEquals("img0", parts[2].getAsString(Telephony.Mms.Part.CONTENT_ID))
        assertNull(parts[2].getAsString(Telephony.Mms.Part.TEXT))
        assertArrayEquals(MmsFixtures.IMAGE_BYTES, imageOutput.toByteArray())
    }

    @Test
    fun `fallback sender and subject from notification are used when pdu omits them`() {
        val mms = sampleMms(from = "").copy(subject = "")

        val result =
            requireNotNull(
                persistence.persist(
                    mms,
                    subscriptionId = null,
                    fallbackFrom = "+79991112233",
                    fallbackSubject = "Тема из push",
                ),
            )

        assertEquals("+79991112233", result.sender)
        assertEquals("Тема из push", result.subject)
        assertEquals(
            "+79991112233",
            mainRowValues().getAsString(Telephony.Mms.SUBJECT).let { _ ->
                insertsTo("content://mms/501/addr").first().getAsString(Telephony.Mms.Addr.ADDRESS)
            },
        )
        assertFalse(mainRowValues().containsKey(Telephony.Mms.SUBSCRIPTION_ID))
    }

    @Test
    fun `text only message sets text_only flag`() {
        val parts =
            listOf(
                MmsPartData("application/smil", text = MmsFixtures.SMIL_TEXT),
                MmsPartData("text/plain", text = "Только текст"),
            )

        val result =
            requireNotNull(
                persistence.persist(
                    sampleMms(parts = parts),
                    subscriptionId = null,
                    fallbackFrom = "",
                    fallbackSubject = "",
                ),
            )

        assertEquals("Только текст", result.body)
        assertEquals(1, mainRowValues().getAsInteger(Telephony.Mms.TEXT_ONLY))
    }

    @Test
    fun `legacy image jpg type is normalized to jpeg and is not text only`() {
        val parts = listOf(MmsPartData("image/jpg", fileName = "old.jpg", data = byteArrayOf(1)))

        requireNotNull(
            persistence.persist(
                sampleMms(parts = parts),
                subscriptionId = null,
                fallbackFrom = "",
                fallbackSubject = "",
            ),
        )

        val types = insertsTo("content://mms/501/part").map { it.getAsString(Telephony.Mms.Part.CONTENT_TYPE) }
        assertEquals(listOf("image/jpeg"), types)
        assertEquals(0, mainRowValues().getAsInteger(Telephony.Mms.TEXT_ONLY))
    }

    @Test
    fun `missing sender fails without touching provider`() {
        val result =
            persistence.persist(
                sampleMms(from = " "),
                subscriptionId = null,
                fallbackFrom = " ",
                fallbackSubject = "",
            )

        assertNull(result)
        assertTrue(provider.inserts.isEmpty())
    }

    @Test
    fun `failed part insert removes the partially persisted message`() {
        failImagePart = true

        val result = persistence.persist(sampleMms(), subscriptionId = 5, fallbackFrom = "", fallbackSubject = "")

        assertNull(result)
        val deleted = provider.deletes.map { call -> call.uri.toString() }
        assertTrue(deleted.contains("content://mms/501"))
        assertNotNull(provider.inserts.firstOrNull { it.uri.toString() == "content://mms" })
    }
}
