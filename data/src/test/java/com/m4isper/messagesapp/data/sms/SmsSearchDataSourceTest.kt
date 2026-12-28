package com.m4isper.messagesapp.data.sms

import android.net.Uri
import android.util.Base64
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.BackupAttachment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class SmsSearchDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms")
    private val source = SmsSearchDataSource(context)

    @Test
    fun `search returns hits newest first up to the limit and escapes like wildcards`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                cursorOf(
                    mapOf(
                        SmsColumns.ID to 7L,
                        SmsColumns.THREAD_ID to 3L,
                        SmsColumns.ADDRESS to "+79990001122",
                        SmsColumns.BODY to "Ваш код 1234",
                        SmsColumns.DATE to 200L,
                        SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                    ),
                    mapOf(
                        SmsColumns.ID to 8L,
                        SmsColumns.THREAD_ID to 4L,
                        SmsColumns.ADDRESS to "+79990003344",
                        SmsColumns.BODY to "Ещё код 1234",
                        SmsColumns.DATE to 100L,
                        SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                    ),
                )
            } else {
                null
            }
        }

        val hits = source.searchSms("100%_", limit = 1)

        assertEquals(1, hits.size)
        val call = provider.queries.first { query -> query.uri.toString() == "content://sms" }
        assertTrue(call.selection.orEmpty().contains("LIKE"))
        assertEquals(listOf("%100\\%\\_%", "%100\\%\\_%"), call.selectionArgs)
        val mmsQuery = provider.queries.first { query -> query.uri.toString() == "content://mms" }
        assertEquals(listOf("%100\\%\\_%"), mmsQuery.selectionArgs)
        assertEquals("sms-7", hits.single().messageKey)
        assertEquals(3L, hits.single().threadId)
        assertEquals("Ваш код 1234", hits.single().body)
    }

    @Test
    fun `backup export maps sms rows with direction and read state`() =
        runBlocking {
            provider.onQuery = { call ->
                if (call.uri.toString() == "content://sms") {
                    cursorOf(
                        mapOf(
                            SmsColumns.THREAD_ID to 3L,
                            SmsColumns.ADDRESS to "+79990001122",
                            SmsColumns.BODY to "Привет",
                            SmsColumns.DATE to 10L,
                            SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                            SmsColumns.READ to 0,
                        ),
                        mapOf(
                            SmsColumns.THREAD_ID to 4L,
                            SmsColumns.ADDRESS to "+79990001122",
                            SmsColumns.BODY to "Ответ",
                            SmsColumns.DATE to 20L,
                            SmsColumns.TYPE to SmsColumns.TYPE_SENT,
                            SmsColumns.READ to 1,
                        ),
                    )
                } else {
                    null
                }
            }

            val backup = source.loadBackupMessages()

            assertEquals(2, backup.size)
            assertEquals(false, backup[0].outgoing)
            assertEquals(false, backup[0].read)
            assertEquals(true, backup[1].outgoing)
            assertEquals("Ответ", backup[1].body)
            assertEquals(3L, backup[0].threadId)
            assertEquals(4L, backup[1].threadId)
        }

    @Test
    fun `search finds mms by subject merges text part and resolves sender`() {
        provider.onQuery = { call ->
            when {
                call.uri.toString() == "content://sms" -> null
                call.uri.toString() == "content://mms" && call.selection.orEmpty().contains("sub LIKE") ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 5L,
                            SmsColumns.THREAD_ID to 9L,
                            SmsColumns.DATE to 100L,
                            SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_INBOX,
                            SmsColumns.READ to 0,
                            SmsColumns.MMS_SUBJECT to "Встреча в 15:00",
                        ),
                    )
                call.uri.toString() == "content://mms/part" ->
                    cursorOf(mapOf("text" to "Возьми документы"))
                call.uri.toString() == "content://mms/5/addr" ->
                    cursorOf(
                        mapOf("address" to "+79990001122", "type" to 137),
                        mapOf("address" to "+79990003344", "type" to 151),
                    )
                else -> null
            }
        }

        val hits = source.searchSms("встреча", limit = 10)

        val hit = hits.single()
        assertEquals("mms-5", hit.messageKey)
        assertTrue(hit.isMms)
        assertEquals(9L, hit.threadId)
        assertEquals("+79990001122", hit.address)
        assertEquals("Встреча в 15:00\nВозьми документы", hit.body)
        assertEquals(100_000L, hit.timestampMillis)
        assertFalse(hit.hasAttachment)
        assertFalse(hit.hasPhoto)
    }

    @Test
    fun `search marks mms hits with attachment and photo flags`() {
        provider.onQuery = { call ->
            when {
                call.uri.toString() == "content://sms" -> null
                call.uri.toString() == "content://mms" && call.selection.orEmpty().contains("sub LIKE") ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 5L,
                            SmsColumns.THREAD_ID to 9L,
                            SmsColumns.DATE to 100L,
                            SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_INBOX,
                            SmsColumns.READ to 1,
                            SmsColumns.MMS_SUBJECT to "Фото",
                        ),
                    )
                call.uri.toString() == "content://mms/part" && call.selection == "mid = ?" ->
                    cursorOf(
                        listOf("ct"),
                        mapOf("ct" to "image/jpeg"),
                        mapOf("ct" to "application/smil"),
                    )
                call.uri.toString() == "content://mms/part" -> cursorOf(listOf("text"), mapOf("text" to "Смотри"))
                call.uri.toString() == "content://mms/5/addr" ->
                    cursorOf(mapOf("address" to "+79990001122", "type" to 137))
                else -> null
            }
        }

        val hit = source.searchSms("фото", limit = 10).single()

        assertTrue(hit.hasAttachment)
        assertTrue(hit.hasPhoto)
    }

    @Test
    fun `search finds mms by text part and respects the shared limit`() {
        provider.onQuery = { call ->
            when {
                call.uri.toString() == "content://sms" ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 1L,
                            SmsColumns.THREAD_ID to 2L,
                            SmsColumns.ADDRESS to "+79990001122",
                            SmsColumns.BODY to "код 1234",
                            SmsColumns.DATE to 50L,
                            SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                        ),
                    )
                call.uri.toString() == "content://mms" && call.selection.orEmpty().contains("sub LIKE") -> null
                call.uri.toString() == "content://mms/part" && call.selection.orEmpty().contains("text LIKE") ->
                    cursorOf(mapOf("mid" to 6L, "text" to "Тоже код 1234"))
                call.uri.toString() == "content://mms" && call.selection == "_id = ?" ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 6L,
                            SmsColumns.THREAD_ID to 9L,
                            SmsColumns.DATE to 200L,
                            SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_SENT,
                            SmsColumns.MMS_SUBJECT to "",
                        ),
                    )
                call.uri.toString() == "content://mms/6/addr" ->
                    cursorOf(mapOf("address" to "+79990003344", "type" to 151))
                else -> null
            }
        }

        val hitsLimited = source.searchSms("1234", limit = 1)
        assertEquals(listOf("mms-6"), hitsLimited.map { it.messageKey })
        assertEquals("+79990003344", hitsLimited.single().address)
        assertEquals("Тоже код 1234", hitsLimited.single().body)

        val hitsAll = source.searchSms("1234", limit = 10)
        assertEquals(listOf("mms-6", "sms-1"), hitsAll.map { it.messageKey })
    }

    @Test
    fun `backup includes mms subject and text parts with direction and read state`() =
        runBlocking {
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://sms" ->
                        cursorOf(
                            mapOf(
                                SmsColumns.THREAD_ID to 5L,
                                SmsColumns.ADDRESS to "+79990001122",
                                SmsColumns.BODY to "SMS",
                                SmsColumns.DATE to 1_000L,
                                SmsColumns.TYPE to SmsColumns.TYPE_INBOX,
                                SmsColumns.READ to 1,
                            ),
                        )
                    "content://mms" ->
                        cursorOf(
                            mapOf(
                                SmsColumns.ID to 4L,
                                SmsColumns.THREAD_ID to 9L,
                                SmsColumns.DATE to 2L,
                                SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_INBOX,
                                SmsColumns.READ to 0,
                                SmsColumns.MMS_SUBJECT to "Тема",
                            ),
                        )
                    "content://mms/part" ->
                        if (call.selection.orEmpty().contains("ct LIKE 'text/%'")) {
                            cursorOf(mapOf("text" to "Текст"))
                        } else {
                            cursorOf(
                                mapOf("_id" to 41L, "ct" to "image/jpeg", "name" to "photo.jpg"),
                                mapOf("_id" to 42L, "ct" to "text/plain", "name" to null),
                                mapOf("_id" to 43L, "ct" to "application/smil", "name" to null),
                                mapOf("_id" to 44L, "ct" to "audio/amr", "name" to ""),
                            )
                        }
                    "content://mms/4/addr" ->
                        cursorOf(mapOf("address" to "+79990005566", "type" to 137))
                    else -> null
                }
            }
            shadowOf(context.contentResolver)
                .registerInputStream(Uri.parse("content://mms/part/41"), ByteArrayInputStream(byteArrayOf(1, 2, 3)))

            val backup = source.loadBackupMessages()

            assertEquals(2, backup.size)
            val mms = backup[1]
            assertTrue(mms.isMms)
            assertEquals("+79990005566", mms.address)
            assertEquals("Тема\nТекст", mms.body)
            assertEquals(2_000L, mms.timestampMillis)
            assertEquals(false, mms.outgoing)
            assertEquals(false, mms.read)
            assertEquals(5L, backup[0].threadId)
            assertEquals(9L, mms.threadId)
            assertEquals(
                listOf(
                    BackupAttachment("image/jpeg", "photo.jpg", dataBase64 = "AQID"),
                    BackupAttachment("audio/amr", "", dataBase64 = null),
                ),
                mms.attachments,
            )
        }

    @Test
    fun `backup keeps vcard parts as attachments and out of the body`() =
        runBlocking {
            val binaryVCard = "BEGIN:VCARD\r\nFN:Anna\r\nEND:VCARD\r\n".toByteArray()
            val inlineVCard = "BEGIN:VCARD\r\nFN:Nikita\r\nEND:VCARD"
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://sms" -> null
                    "content://mms" ->
                        cursorOf(
                            mapOf(
                                SmsColumns.ID to 4L,
                                SmsColumns.THREAD_ID to 9L,
                                SmsColumns.DATE to 2L,
                                SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_INBOX,
                                SmsColumns.READ to 1,
                                SmsColumns.MMS_SUBJECT to "Тема",
                            ),
                        )
                    "content://mms/part" ->
                        if (call.selection.orEmpty().contains("ct LIKE 'text/%'")) {
                            cursorOf(
                                mapOf("ct" to "text/plain", "text" to "Текст"),
                                mapOf("ct" to "text/vcard", "text" to inlineVCard),
                            )
                        } else {
                            cursorOf(
                                mapOf("_id" to 51L, "ct" to "image/jpeg", "name" to "photo.jpg", "text" to null),
                                mapOf("_id" to 52L, "ct" to "text/x-vcard", "name" to "Anna.vcf", "text" to null),
                                mapOf(
                                    "_id" to 53L,
                                    "ct" to "text/vcard",
                                    "name" to "Nikita.vcf",
                                    "text" to inlineVCard,
                                ),
                                mapOf("_id" to 54L, "ct" to "text/plain", "name" to null, "text" to "Текст"),
                            )
                        }
                    "content://mms/4/addr" ->
                        cursorOf(mapOf("address" to "+79990005566", "type" to 137))
                    else -> null
                }
            }
            shadowOf(context.contentResolver)
                .registerInputStream(Uri.parse("content://mms/part/51"), ByteArrayInputStream(byteArrayOf(1, 2, 3)))
            shadowOf(context.contentResolver)
                .registerInputStream(Uri.parse("content://mms/part/52"), ByteArrayInputStream(binaryVCard))

            val mms = source.loadBackupMessages().single()

            assertEquals("Тема\nТекст", mms.body)
            assertEquals(
                listOf(
                    "image/jpeg" to "photo.jpg",
                    "text/x-vcard" to "Anna.vcf",
                    "text/vcard" to "Nikita.vcf",
                ),
                mms.attachments.map { it.contentType to it.fileName },
            )
            assertEquals("AQID", mms.attachments[0].dataBase64)
            assertEquals(
                binaryVCard.toList(),
                Base64.decode(mms.attachments[1].dataBase64, Base64.NO_WRAP).toList(),
            )
            assertEquals(
                inlineVCard,
                String(Base64.decode(mms.attachments[2].dataBase64, Base64.NO_WRAP), Charsets.UTF_8),
            )
        }
}
