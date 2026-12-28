package com.m4isper.messagesapp.data.mms

import android.net.Uri
import com.m4isper.messagesapp.data.mmslib.pdu.PduHeaders
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.VCard
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream

/** Повторная отправка читает упавшую MMS из провайдера: vCard должен остаться вложением. */
@RunWith(RobolectricTestRunner::class)
class MmsOutgoingReaderTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("mms")
    private val reader = MmsOutgoingReader(context)

    @Test
    fun `vcard part is restored as an attachment, not as message text`() {
        val vcardBytes = "BEGIN:VCARD\r\nFN:Anna\r\nEND:VCARD\r\n".toByteArray()
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://mms/5" -> cursorOf(mapOf("sub" to "Тема"))
                "content://mms/5/addr" -> cursorOf(mapOf("address" to "+79990001122", "type" to PduHeaders.TO))
                "content://mms/part" ->
                    cursorOf(
                        mapOf("_id" to 41L, "ct" to "text/plain", "name" to null, "text" to "Смотри"),
                        mapOf("_id" to 42L, "ct" to "text/x-vcard", "name" to "Anna.vcf", "text" to null),
                    )
                else -> null
            }
        }
        shadowOf(context.contentResolver)
            .registerInputStream(Uri.parse("content://mms/part/42"), ByteArrayInputStream(vcardBytes))

        val outgoing = reader.read(5L, fallbackAddress = "+70000000000")

        requireNotNull(outgoing)
        assertEquals("Смотри", outgoing.body)
        val attachment = outgoing.attachments.single()
        assertEquals(VCard.MIME_TYPE, attachment.contentType)
        assertEquals("Anna.vcf", attachment.fileName)
        assertEquals(vcardBytes.toList(), attachment.data.toList())
    }
}
