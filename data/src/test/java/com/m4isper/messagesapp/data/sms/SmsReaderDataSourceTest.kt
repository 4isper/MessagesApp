package com.m4isper.messagesapp.data.sms

import android.net.Uri
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.MmsAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class SmsReaderDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val reader = SmsReaderDataSource(context)

    @Test
    fun `conversation rows parse recipient ids and tolerate empty values`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://mms-sms/conversations?simple=true") {
                cursorOf(
                    mapOf(
                        SmsColumns.ID to 7L,
                        SmsColumns.DATE to 1_700_000_000_000L,
                        SmsColumns.MESSAGE_COUNT to 4,
                        SmsColumns.SNIPPET to "Привет",
                        SmsColumns.RECIPIENT_IDS to "5 x 6",
                    ),
                    mapOf(
                        SmsColumns.ID to 8L,
                        SmsColumns.DATE to 1_699_000_000_000L,
                        SmsColumns.MESSAGE_COUNT to 1,
                        SmsColumns.SNIPPET to null,
                        SmsColumns.RECIPIENT_IDS to null,
                    ),
                )
            } else {
                null
            }
        }

        val rows = reader.loadConversationRows()

        assertEquals(
            listOf(
                RawConversation(7L, 1_700_000_000_000L, 4, "Привет", listOf(5L, 6L)),
                RawConversation(8L, 1_699_000_000_000L, 1, "", emptyList()),
            ),
            rows,
        )
        val query = provider.queries.single()
        assertEquals("true", query.uri.getQueryParameter("simple"))
        assertEquals("date DESC", query.sortOrder)
    }

    @Test
    fun `canonical addresses return only requested ids`() {
        provider.onQuery = {
            cursorOf(
                mapOf(SmsColumns.CANONICAL_ID to 5L, SmsColumns.CANONICAL_ADDRESS to "+79990000005"),
                mapOf(SmsColumns.CANONICAL_ID to 6L, SmsColumns.CANONICAL_ADDRESS to "+79990000006"),
                mapOf(SmsColumns.CANONICAL_ID to 9L, SmsColumns.CANONICAL_ADDRESS to "+79990000009"),
            )
        }

        assertEquals(
            mapOf(5L to "+79990000005", 6L to "+79990000006"),
            reader.loadCanonicalAddresses(setOf(5L, 6L)),
        )
        assertEquals(emptyMap<Long, String>(), reader.loadCanonicalAddresses(emptySet()))
        assertEquals(1, provider.queries.size)
    }

    @Test
    fun `unread counts sum sms and mms per thread`() {
        provider.onQuery = { call ->
            when {
                call.uri.toString() == "content://sms" && call.selection == "read = 0" ->
                    cursorOf(
                        mapOf(SmsColumns.ID to 1L, SmsColumns.THREAD_ID to 7L),
                        mapOf(SmsColumns.ID to 2L, SmsColumns.THREAD_ID to 7L),
                        mapOf(SmsColumns.ID to 3L, SmsColumns.THREAD_ID to 8L),
                    )
                call.uri.toString() == "content://mms" && call.selection == "read = 0" ->
                    cursorOf(
                        mapOf(SmsColumns.ID to 4L, SmsColumns.THREAD_ID to 8L),
                        mapOf(SmsColumns.ID to 5L, SmsColumns.THREAD_ID to 9L),
                    )
                else -> null
            }
        }

        assertEquals(mapOf(7L to 2, 8L to 2, 9L to 1), reader.loadUnreadCounts())
        assertEquals(listOf("content://sms", "content://mms"), provider.queries.map { it.uri.toString() })
        assertTrue(provider.queries.all { it.selection == "read = 0" })
    }

    @Test
    fun `unread counts skip a table that denies access`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                throw SecurityException("denied")
            }
            cursorOf(mapOf(SmsColumns.ID to 5L, SmsColumns.THREAD_ID to 9L))
        }

        assertEquals(mapOf(9L to 1), reader.loadUnreadCounts())
    }

    @Test
    fun `unread counts apply local read and unread overrides`() {
        provider.onQuery = { call ->
            when {
                call.uri.toString() == "content://sms" && call.selection == "read = 0" ->
                    cursorOf(
                        mapOf(SmsColumns.ID to 1L, SmsColumns.THREAD_ID to 7L),
                        mapOf(SmsColumns.ID to 2L, SmsColumns.THREAD_ID to 7L),
                    )
                call.uri.toString() == "content://mms" && call.selection == "read = 0" -> cursorOf()
                else -> null
            }
        }
        val localRead =
            LocalReadState(
                readThreads = mapOf("sms-1" to 7L),
                unreadThreads = mapOf("sms-2" to 7L, "sms-9" to 7L),
            )

        val counts = reader.loadUnreadCounts(localRead)

        // sms-1 прочитан локально, sms-2 уже непрочитан в провайдере, sms-9 — прочитан в провайдере.
        assertEquals(mapOf(7L to 2), counts)
    }

    @Test
    fun `recent messages take only the requested number of newest rows`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                cursorOf(
                    smsRow(3, SmsColumns.TYPE_INBOX, SmsColumns.STATUS_NONE, read = 1, subId = null),
                    smsRow(2, SmsColumns.TYPE_INBOX, SmsColumns.STATUS_NONE, read = 1, subId = null),
                    smsRow(1, SmsColumns.TYPE_INBOX, SmsColumns.STATUS_NONE, read = 1, subId = null),
                )
            } else {
                null
            }
        }

        val recent = reader.loadRecentMessages(7L, 2)

        assertEquals(listOf(2L, 3L), recent.map { it.id })
        val smsQuery = provider.queries.first { it.uri.toString() == "content://sms" }
        assertEquals("date DESC", smsQuery.sortOrder)
    }

    @Test
    fun `messages overlay local read state`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                cursorOf(
                    smsRow(1, SmsColumns.TYPE_INBOX, SmsColumns.STATUS_NONE, read = 0, subId = null),
                    smsRow(2, SmsColumns.TYPE_INBOX, SmsColumns.STATUS_NONE, read = 1, subId = null),
                )
            } else {
                null
            }
        }
        val localRead = LocalReadState(readThreads = mapOf("sms-1" to 7L), unreadThreads = mapOf("sms-2" to 7L))

        val messages = reader.loadMessages(7L, localRead)

        assertEquals(listOf(true, false), messages.map { it.isRead })
    }

    @Test
    fun `read states and latest key come from provider rows`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" ->
                    if (call.projection == listOf(SmsColumns.ID, SmsColumns.READ)) {
                        cursorOf(
                            mapOf(SmsColumns.ID to 1L, SmsColumns.READ to 0),
                            mapOf(SmsColumns.ID to 2L, SmsColumns.READ to 1),
                        )
                    } else {
                        cursorOf(mapOf(SmsColumns.ID to 2L))
                    }
                "content://mms" ->
                    if (call.projection == listOf(SmsColumns.ID, SmsColumns.READ)) {
                        cursorOf(mapOf(SmsColumns.ID to 6L, SmsColumns.READ to 0))
                    } else {
                        cursorOf()
                    }
                else -> null
            }
        }

        assertEquals(mapOf("sms-1" to false, "sms-2" to true, "mms-6" to false), reader.loadMessageReadStates(7L))
        assertEquals("sms-2", reader.latestMessageKey(7L))
    }

    @Test
    fun `conversation rows are empty when provider denies access`() {
        provider.onQuery = { throw SecurityException("denied") }

        assertEquals(emptyList<RawConversation>(), reader.loadConversationRows())
    }

    @Test
    fun `canonical addresses are empty when provider denies access`() {
        provider.onQuery = { throw SecurityException("denied") }

        assertEquals(emptyMap<Long, String>(), reader.loadCanonicalAddresses(setOf(5L)))
    }

    @Test
    fun `sms messages map every provider type and status`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                cursorOf(
                    smsRow(id = 1, type = SmsColumns.TYPE_INBOX, status = null, read = 0, subId = null),
                    smsRow(id = 2, type = SmsColumns.TYPE_SENT, status = SmsColumns.STATUS_NONE, read = 1, subId = 2),
                    smsRow(
                        id = 3,
                        type = SmsColumns.TYPE_SENT,
                        status = SmsColumns.STATUS_FAILED,
                        read = 1,
                        subId = -1,
                    ),
                    smsRow(
                        id = 4,
                        type = SmsColumns.TYPE_DRAFT,
                        status = SmsColumns.STATUS_NONE,
                        read = 1,
                        subId = null,
                    ),
                    smsRow(
                        id = 5,
                        type = SmsColumns.TYPE_OUTBOX,
                        status = SmsColumns.STATUS_NONE,
                        read = 1,
                        subId = null,
                    ),
                    smsRow(
                        id = 6,
                        type = SmsColumns.TYPE_QUEUED,
                        status = SmsColumns.STATUS_NONE,
                        read = 1,
                        subId = null,
                    ),
                    smsRow(
                        id = 7,
                        type = SmsColumns.TYPE_FAILED,
                        status = SmsColumns.STATUS_NONE,
                        read = 1,
                        subId = null,
                    ),
                    smsRow(id = 8, type = 99, status = SmsColumns.STATUS_NONE, read = 1, subId = null),
                )
            } else {
                null
            }
        }

        val messages = reader.loadMessages(7L)

        assertEquals(
            listOf(
                smsMessage(id = 1, status = MessageStatus.RECEIVED, read = false),
                smsMessage(id = 2, status = MessageStatus.SENT, read = true, subscriptionId = 2),
                smsMessage(id = 3, status = MessageStatus.FAILED, read = true),
                smsMessage(id = 4, status = MessageStatus.DRAFT, read = true),
                smsMessage(id = 5, status = MessageStatus.SENDING, read = true),
                smsMessage(id = 6, status = MessageStatus.SENDING, read = true),
                smsMessage(id = 7, status = MessageStatus.FAILED, read = true),
            ),
            messages,
        )
        val smsQuery = provider.queries.first { it.uri.toString() == "content://sms" }
        assertEquals("thread_id = ?", smsQuery.selection)
        assertEquals(listOf("7"), smsQuery.selectionArgs)
        assertEquals("date ASC, _id ASC", smsQuery.sortOrder)
    }

    @Test
    fun `sms messages sort by date within the thread`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://sms") {
                cursorOf(
                    smsRow(
                        id = 2,
                        type = SmsColumns.TYPE_INBOX,
                        status = SmsColumns.STATUS_NONE,
                        read = 0,
                        subId = null,
                    ),
                    smsRow(
                        id = 1,
                        type = SmsColumns.TYPE_SENT,
                        status = SmsColumns.STATUS_NONE,
                        read = 1,
                        subId = null,
                    ),
                )
            } else {
                null
            }
        }

        assertEquals(listOf(1L, 2L), reader.loadMessages(7L).map { it.id })
    }

    @Test
    fun `mms messages merge with sms and convert dates from seconds`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" ->
                    cursorOf(
                        smsRow(
                            id = 1,
                            type = SmsColumns.TYPE_SENT,
                            status = SmsColumns.STATUS_NONE,
                            read = 1,
                            subId = null,
                        ).plus(SmsColumns.DATE to 5_000L),
                        smsRow(
                            id = 2,
                            type = SmsColumns.TYPE_INBOX,
                            status = SmsColumns.STATUS_NONE,
                            read = 0,
                            subId = null,
                        ).plus(SmsColumns.DATE to 2_000L),
                    )
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 1, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 3, subject = "Тема", read = 0),
                        mmsRow(id = 2, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 5, subject = null, read = 1),
                    )
                else -> null
            }
        }

        val messages = reader.loadMessages(7L)

        assertEquals(listOf("sms-2", "mms-1", "mms-2", "sms-1"), messages.map { it.stableKey })
        assertEquals(
            Message(
                id = 1L,
                threadId = 7L,
                address = "",
                body = "Тема",
                timestampMillis = 3_000L,
                direction = MessageDirection.INCOMING,
                status = MessageStatus.RECEIVED,
                isRead = false,
                isMms = true,
            ),
            messages.first { it.stableKey == "mms-1" },
        )
        val sentMms = messages.first { it.stableKey == "mms-2" }
        assertEquals("", sentMms.body)
        assertEquals(5_000L, sentMms.timestampMillis)
        assertEquals(MessageStatus.SENT, sentMms.status)
        assertNull(sentMms.subscriptionId)
    }

    @Test
    fun `mms text parts join the body and media parts become attachments`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 5, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 10, subject = "Тема", read = 0),
                    )
                "content://mms/part" ->
                    cursorOf(
                        mapOf(
                            "_id" to 51L,
                            "mid" to 5L,
                            "ct" to "text/plain",
                            "text" to "Привет из MMS",
                            "name" to null,
                        ),
                        mapOf("_id" to 52L, "mid" to 5L, "ct" to "image/jpeg", "text" to null, "name" to "photo.jpg"),
                        mapOf(
                            "_id" to 53L,
                            "mid" to 5L,
                            "ct" to "application/smil",
                            "text" to "<smil/>",
                            "name" to null,
                        ),
                        mapOf("_id" to 54L, "mid" to 5L, "ct" to "audio/amr", "text" to null, "name" to null),
                    )
                else -> null
            }
        }

        val mms = reader.loadMessages(7L).single()

        assertEquals("Тема\nПривет из MMS", mms.body)
        assertEquals(
            listOf(
                MmsAttachment(partId = 52L, contentType = "image/jpeg", fileName = "photo.jpg"),
                MmsAttachment(partId = 54L, contentType = "audio/amr"),
            ),
            mms.attachments,
        )
        val partsQuery = provider.queries.first { it.uri.toString() == "content://mms/part" }
        assertEquals("mid = ?", partsQuery.selection)
        assertEquals(listOf("5"), partsQuery.selectionArgs)
    }

    @Test
    fun `mms vcard part becomes an attachment instead of body text`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 8, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 14, subject = "Тема", read = 0),
                    )
                "content://mms/part" ->
                    cursorOf(
                        mapOf(
                            "_id" to 70L,
                            "mid" to 8L,
                            "ct" to "text/plain",
                            "text" to "Держи контакт",
                            "name" to null,
                        ),
                        mapOf("_id" to 71L, "mid" to 8L, "ct" to "text/x-vcard", "text" to null, "name" to "Anna.vcf"),
                    )
                else -> null
            }
        }

        val mms = reader.loadMessages(7L).single()

        assertEquals("Тема\nДержи контакт", mms.body)
        assertEquals(
            listOf(MmsAttachment(partId = 71L, contentType = "text/x-vcard", fileName = "Anna.vcf")),
            mms.attachments,
        )
        assertTrue(mms.attachments.single().isVCard)
        assertTrue(mms.slides.isEmpty())
    }

    @Test
    fun `mms vcard stored inline does not leak into the body`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 9, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 15, subject = "", read = 1),
                    )
                "content://mms/part" ->
                    cursorOf(
                        mapOf(
                            "_id" to 72L,
                            "mid" to 9L,
                            "ct" to "text/vcard",
                            "text" to "BEGIN:VCARD\nFN:Anna\nEND:VCARD",
                            "name" to null,
                            "fn" to "contact.vcf",
                        ),
                    )
                else -> null
            }
        }

        val mms = reader.loadMessages(7L).single()

        assertEquals("", mms.body)
        assertEquals(
            listOf(MmsAttachment(partId = 72L, contentType = "text/vcard", fileName = "contact.vcf")),
            mms.attachments,
        )
        assertTrue(mms.attachments.single().isVCard)
    }

    @Test
    fun `mms smil presentation becomes ordered slides with captions`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 8, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 20, subject = "Слайды", read = 0),
                    )
                "content://mms/part" ->
                    cursorOf(
                        mapOf(
                            "_id" to 81L,
                            "mid" to 8L,
                            "ct" to "application/smil",
                            "text" to
                                "<smil><body>" +
                                "<par dur=\"5s\"><img src=\"cid:image1.jpg\"/><text src=\"cid:text1.txt\"/></par>" +
                                "<par dur=\"3s\"><img src=\"image2.png\"/><text>Второй</text></par>" +
                                "</body></smil>",
                            "name" to null,
                        ),
                        mapOf(
                            "_id" to 82L,
                            "mid" to 8L,
                            "ct" to "image/jpeg",
                            "text" to null,
                            "name" to "image1.jpg",
                            "cid" to "image1.jpg",
                            "fn" to "image1.jpg",
                        ),
                        mapOf(
                            "_id" to 83L,
                            "mid" to 8L,
                            "ct" to "text/plain",
                            "text" to "Подпись",
                            "name" to "text1.txt",
                            "cid" to "text1.txt",
                        ),
                        mapOf(
                            "_id" to 84L,
                            "mid" to 8L,
                            "ct" to "image/png",
                            "text" to null,
                            "name" to "image2.png",
                            "cl" to "http://mms/image2.png",
                        ),
                    )
                else -> null
            }
        }

        val mms = reader.loadMessages(7L).single()

        assertEquals(2, mms.attachments.size)
        assertEquals(listOf(82L, 84L), mms.attachments.map { it.partId })
        assertEquals(2, mms.slides.size)
        assertEquals(82L, mms.slides[0].imagePartId)
        assertEquals("Подпись", mms.slides[0].caption)
        assertEquals(5_000L, mms.slides[0].durationMillis)
        assertEquals(84L, mms.slides[1].imagePartId)
        assertEquals("Второй", mms.slides[1].caption)
        assertEquals(3_000L, mms.slides[1].durationMillis)
    }

    @Test
    fun `mms text part stored as a file is decoded from the part stream`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 6, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 12, subject = "Тема", read = 1),
                    )
                "content://mms/part" ->
                    cursorOf(
                        mapOf(
                            "_id" to 61L,
                            "mid" to 6L,
                            "ct" to "text/plain",
                            "text" to null,
                            "name" to null,
                            "chset" to 106,
                        ),
                    )
                else -> null
            }
        }
        shadowOf(context.contentResolver)
            .registerInputStream(
                Uri.parse("content://mms/part/61"),
                ByteArrayInputStream("Привет из потока".toByteArray()),
            )

        val mms = reader.loadMessages(7L).single()

        assertEquals("Тема\nПривет из потока", mms.body)
        assertTrue(mms.attachments.isEmpty())
    }

    @Test
    fun `mms parts query failure keeps subject as body`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(id = 9, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 3, subject = "Тема", read = 0),
                    )
                "content://mms/part" -> throw SecurityException("denied")
                else -> null
            }
        }

        val mms = reader.loadMessages(7L).single()

        assertEquals("Тема", mms.body)
        assertTrue(mms.attachments.isEmpty())
    }

    @Test
    fun `mms sender address is read from the addr table`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" -> null
                "content://mms" ->
                    cursorOf(
                        mmsRow(
                            id = 5,
                            box = SmsColumns.MMS_BOX_INBOX,
                            dateSeconds = 10,
                            subject = "Тема",
                            read = 0,
                        ),
                    )
                "content://mms/part" -> null
                "content://mms/5/addr" ->
                    cursorOf(
                        mapOf("address" to ADDRESS, "type" to 137),
                        mapOf("address" to "1010", "type" to 151),
                    )
                else -> null
            }
        }

        val mms = reader.loadMessages(7L).single()

        assertEquals(ADDRESS, mms.address)
    }

    @Test
    fun `mms message boxes map to directions and statuses`() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://mms") {
                cursorOf(
                    mmsRow(id = 1, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 10, subject = null, read = 0),
                    mmsRow(id = 2, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 20, subject = null, read = 1),
                    mmsRow(id = 3, box = SmsColumns.MMS_BOX_DRAFTS, dateSeconds = 30, subject = null, read = 1),
                    mmsRow(id = 4, box = SmsColumns.MMS_BOX_OUTBOX, dateSeconds = 40, subject = null, read = 1),
                    mmsRow(id = 5, box = SmsColumns.MMS_BOX_FAILED, dateSeconds = 50, subject = null, read = 1),
                    mmsRow(id = 6, box = 99, dateSeconds = 60, subject = null, read = 1),
                )
            } else {
                null
            }
        }

        val messages = reader.loadMessages(7L)

        assertEquals(
            listOf(
                MessageDirection.INCOMING to MessageStatus.RECEIVED,
                MessageDirection.OUTGOING to MessageStatus.SENT,
                MessageDirection.OUTGOING to MessageStatus.DRAFT,
                MessageDirection.OUTGOING to MessageStatus.SENDING,
                MessageDirection.OUTGOING to MessageStatus.FAILED,
            ),
            messages.map { it.direction to it.status },
        )
        assertTrue(messages.all { it.isMms && it.address.isEmpty() })
        assertFalse(messages.first().isRead)
    }

    @Test
    fun `mms read failure falls back to sms messages`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" ->
                    cursorOf(
                        smsRow(
                            id = 1,
                            type = SmsColumns.TYPE_INBOX,
                            status = SmsColumns.STATUS_NONE,
                            read = 1,
                            subId = null,
                        ),
                    )
                "content://mms" -> throw SecurityException("denied")
                else -> null
            }
        }

        assertEquals(listOf(1L), reader.loadMessages(7L).map { it.id })
        val mmsQuery = provider.queries.first { it.uri.toString() == "content://mms" }
        assertEquals("thread_id = ?", mmsQuery.selection)
        assertEquals(listOf("7"), mmsQuery.selectionArgs)
    }

    private fun smsRow(
        id: Long,
        type: Int,
        status: Int?,
        read: Int,
        subId: Int?,
    ): Map<String, Any?> =
        mapOf(
            SmsColumns.ID to id,
            SmsColumns.THREAD_ID to 7L,
            SmsColumns.ADDRESS to ADDRESS,
            SmsColumns.BODY to "Текст $id",
            SmsColumns.DATE to id * 100L,
            SmsColumns.TYPE to type,
            SmsColumns.READ to read,
            SmsColumns.STATUS to status,
            SmsColumns.SUB_ID to subId,
        )

    private fun mmsRow(
        id: Long,
        box: Int,
        dateSeconds: Long,
        subject: String?,
        read: Int,
    ): Map<String, Any?> =
        mapOf(
            SmsColumns.ID to id,
            SmsColumns.THREAD_ID to 7L,
            SmsColumns.DATE to dateSeconds,
            SmsColumns.MMS_MESSAGE_BOX to box,
            SmsColumns.READ to read,
            SmsColumns.MMS_SUBJECT to subject,
        )

    private fun smsMessage(
        id: Long,
        status: MessageStatus,
        read: Boolean,
        subscriptionId: Int? = null,
    ): Message =
        Message(
            id = id,
            threadId = 7L,
            address = ADDRESS,
            body = "Текст $id",
            timestampMillis = id * 100L,
            direction = if (status == MessageStatus.RECEIVED) MessageDirection.INCOMING else MessageDirection.OUTGOING,
            status = status,
            isRead = read,
            subscriptionId = subscriptionId,
        )

    private companion object {
        const val ADDRESS = "+79990000007"
    }
}
