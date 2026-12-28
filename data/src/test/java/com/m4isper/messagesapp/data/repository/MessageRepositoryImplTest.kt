package com.m4isper.messagesapp.data.repository

import android.Manifest
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.mms.SharedPrefsMmsReportStore
import com.m4isper.messagesapp.data.sms.LocalReadStore
import com.m4isper.messagesapp.data.sms.SharedPrefsDeliveryStore
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsWriterDataSource
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class MessageRepositoryImplTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val deliveryStore = SharedPrefsDeliveryStore(context)
    private val mmsReports = SharedPrefsMmsReportStore(context)
    private val localReadStore = LocalReadStore(context)
    private val repository =
        MessageRepositoryImpl(
            context = context,
            reader = SmsReaderDataSource(context),
            writer = SmsWriterDataSource(context),
            deliveryStore = deliveryStore,
            mmsReports = mmsReports,
            contacts = ContactsLookupDataSource(context),
            localReadStore = localReadStore,
        )

    @Test
    fun `messages overlay delivery reports only on outgoing sms`() =
        runBlocking {
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://sms" ->
                        cursorOf(
                            smsRow(id = 1, type = SmsColumns.TYPE_SENT, date = 100),
                            smsRow(id = 2, type = SmsColumns.TYPE_OUTBOX, date = 200),
                            smsRow(id = 3, type = SmsColumns.TYPE_INBOX, date = 300, read = 0),
                            smsRow(id = 4, type = SmsColumns.TYPE_SENT, date = 400),
                        )
                    "content://mms" -> cursorOf(mmsRow(id = 6, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 5))
                    else -> null
                }
            }
            deliveryStore.record(1L, DeliveryState.DELIVERED)
            deliveryStore.record(2L, DeliveryState.FAILED)
            deliveryStore.record(3L, DeliveryState.DELIVERED)
            deliveryStore.record(4L, DeliveryState.DELIVERED)
            deliveryStore.record(6L, DeliveryState.DELIVERED)

            val messages = repository.observeMessages(5L).first()

            assertEquals(listOf("sms-1", "sms-2", "sms-3", "sms-4", "mms-6"), messages.map { it.stableKey })
            assertEquals(
                listOf(
                    DeliveryState.DELIVERED,
                    DeliveryState.FAILED,
                    null,
                    DeliveryState.DELIVERED,
                    null,
                ),
                messages.map { it.delivery },
            )
            val smsQuery = provider.queries.first { it.uri.toString() == "content://sms" }
            assertEquals("thread_id = ?", smsQuery.selection)
            assertEquals(listOf("5"), smsQuery.selectionArgs)
        }

    @Test
    fun `delete message removes the row and clears delivery report only for sms`() =
        runBlocking {
            provider.onDelete = { 1 }
            deliveryStore.record(1L, DeliveryState.DELIVERED)
            deliveryStore.record(6L, DeliveryState.DELIVERED)
            mmsReports.record(6L, DeliveryState.READ)

            val sms = failedOutgoing(id = 1L)
            val mms = failedOutgoing(id = 6L).copy(isMms = true)

            assertTrue(repository.deleteMessage(sms))
            assertTrue(repository.deleteMessage(mms))

            assertEquals(listOf("content://sms/1", "content://mms/6"), provider.deletes.map { it.uri.toString() })
            assertEquals(mapOf(6L to DeliveryState.DELIVERED), deliveryStore.states.first())
            assertTrue(mmsReports.states.first().isEmpty())
        }

    @Test
    fun `forbidden delete keeps the delivery report`() =
        runBlocking {
            provider.onDelete = { throw SecurityException("denied") }
            deliveryStore.record(1L, DeliveryState.DELIVERED)

            val deleted = repository.deleteMessage(failedOutgoing(id = 1L))

            assertFalse(deleted)
            assertEquals(mapOf(1L to DeliveryState.DELIVERED), deliveryStore.states.first())
        }

    private fun smsRow(
        id: Long,
        type: Int,
        date: Long,
        read: Int = 1,
    ): Map<String, Any?> =
        mapOf(
            SmsColumns.ID to id,
            SmsColumns.THREAD_ID to 5L,
            SmsColumns.ADDRESS to "+79990000005",
            SmsColumns.BODY to "Текст $id",
            SmsColumns.DATE to date,
            SmsColumns.TYPE to type,
            SmsColumns.READ to read,
            SmsColumns.STATUS to SmsColumns.STATUS_NONE,
            SmsColumns.SUB_ID to null,
        )

    private fun mmsRow(
        id: Long,
        box: Int,
        dateSeconds: Long,
    ): Map<String, Any?> =
        mapOf(
            SmsColumns.ID to id,
            SmsColumns.THREAD_ID to 5L,
            SmsColumns.DATE to dateSeconds,
            SmsColumns.MMS_MESSAGE_BOX to box,
            SmsColumns.READ to 1,
            SmsColumns.MMS_SUBJECT to "Тема",
        )

    private fun failedOutgoing(id: Long): Message =
        Message(
            id = id,
            threadId = 5L,
            address = "+79990000005",
            body = "Текст",
            timestampMillis = 100L,
            direction = MessageDirection.OUTGOING,
            status = MessageStatus.FAILED,
            isRead = true,
        )

    @Test
    fun `mms delivery and read reports overlay only outgoing mms`() =
        runBlocking {
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://sms" -> null
                    "content://mms" ->
                        cursorOf(
                            mmsRow(id = 6, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 5),
                            mmsRow(id = 7, box = SmsColumns.MMS_BOX_SENT, dateSeconds = 6),
                            mmsRow(id = 8, box = SmsColumns.MMS_BOX_INBOX, dateSeconds = 7),
                        )
                    else -> null
                }
            }
            mmsReports.record(6L, DeliveryState.DELIVERED)
            mmsReports.record(7L, DeliveryState.READ)
            mmsReports.record(8L, DeliveryState.DELIVERED)

            val messages = repository.observeMessages(5L).first()

            assertEquals(
                listOf(DeliveryState.DELIVERED, DeliveryState.READ, null),
                messages.map { it.delivery },
            )
        }

    @Test
    fun `local read overrides provider read flag`() =
        runBlocking {
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://sms" ->
                        cursorOf(
                            smsRow(id = 1, type = SmsColumns.TYPE_INBOX, date = 100, read = 0),
                            smsRow(id = 2, type = SmsColumns.TYPE_INBOX, date = 200, read = 1),
                        )
                    else -> null
                }
            }
            localReadStore.markThreadRead(5L, mapOf("sms-1" to false))
            localReadStore.markMessageUnread(5L, "sms-2", providerRead = true)

            val messages = repository.observeMessages(5L).first()

            assertEquals(listOf(true, false), messages.map { it.isRead })
        }

    @Test
    fun `recent messages request newest rows and keep only the limit`() =
        runBlocking {
            provider.onQuery = { call ->
                when {
                    call.uri.toString() == "content://sms" && call.sortOrder == "date DESC" ->
                        cursorOf(
                            smsRow(id = 3, type = SmsColumns.TYPE_INBOX, date = 300),
                            smsRow(id = 2, type = SmsColumns.TYPE_INBOX, date = 200),
                            smsRow(id = 1, type = SmsColumns.TYPE_INBOX, date = 100),
                        )
                    else -> null
                }
            }

            val recent = repository.loadRecentMessages(5L, 2)

            assertEquals(listOf("sms-2", "sms-3"), recent.map { it.stableKey })
            val smsQuery = provider.queries.first { it.uri.toString() == "content://sms" }
            assertEquals("date DESC", smsQuery.sortOrder)
        }

    @Test
    fun `sender label is resolved once per unique address per load`() =
        runBlocking {
            val contactsProvider = registerFakeProvider("com.android.contacts")
            shadowOf(context).grantPermissions(Manifest.permission.READ_CONTACTS)
            contactsProvider.onQuery = {
                cursorOf(mapOf("_id" to 7L, "display_name" to "Анна", "photo_uri" to null))
            }
            provider.onQuery = { call ->
                if (call.uri.toString() == "content://sms") {
                    cursorOf(
                        smsRow(id = 1, type = SmsColumns.TYPE_INBOX, date = 100, read = 0),
                        smsRow(id = 2, type = SmsColumns.TYPE_INBOX, date = 200, read = 0),
                        smsRow(id = 3, type = SmsColumns.TYPE_INBOX, date = 300, read = 0),
                    )
                } else {
                    null
                }
            }

            val messages = repository.observeMessages(5L).first()

            assertTrue(messages.all { it.senderLabel == "Анна" })
            assertEquals(1, contactsProvider.queries.size)
        }

    @Test
    fun `incoming messages get the sender label from contacts lookup`() =
        runBlocking {
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://sms" ->
                        cursorOf(
                            smsRow(id = 1, type = SmsColumns.TYPE_INBOX, date = 100, read = 0),
                            smsRow(id = 2, type = SmsColumns.TYPE_SENT, date = 200),
                        )
                    else -> null
                }
            }

            val messages = repository.observeMessages(5L).first()

            assertEquals("+79990000005", messages.first { it.id == 1L && !it.isMms }.senderLabel)
            assertEquals("", messages.first { it.id == 2L && !it.isMms }.senderLabel)
        }
}
