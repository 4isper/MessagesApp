package com.m4isper.messagesapp.data.sms

import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SmsKeyLookupDataSourceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms")
    private val source = SmsKeyLookupDataSource(context)

    @Test
    fun `loadByKeys returns starred sms and mms newest first and ignores malformed keys`() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://sms" ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 7L,
                            SmsColumns.THREAD_ID to 3L,
                            SmsColumns.ADDRESS to "+79990001122",
                            SmsColumns.BODY to "Старое SMS",
                            SmsColumns.DATE to 100L,
                        ),
                    )
                "content://mms" ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 5L,
                            SmsColumns.THREAD_ID to 9L,
                            SmsColumns.DATE to 200L,
                            SmsColumns.MMS_MESSAGE_BOX to SmsColumns.MMS_BOX_INBOX,
                            SmsColumns.MMS_SUBJECT to "Тема",
                        ),
                    )
                "content://mms/part" -> cursorOf(mapOf("text" to "Текст MMS"))
                "content://mms/5/addr" -> cursorOf(mapOf("address" to "+79990003344", "type" to 137))
                else -> null
            }
        }

        val hits = source.loadByKeys(setOf("sms-7", "mms-5", "garbage", "sms-x", "mms--1"))

        assertEquals(listOf("mms-5", "sms-7"), hits.map { it.messageKey })
        val mms = hits[0]
        assertTrue(mms.isMms)
        assertEquals(9L, mms.threadId)
        assertEquals("+79990003344", mms.address)
        assertEquals("Тема\nТекст MMS", mms.body)
        assertEquals(200_000L, mms.timestampMillis)
        val sms = hits[1]
        assertEquals(3L, sms.threadId)
        assertEquals("+79990001122", sms.address)
        assertEquals("Старое SMS", sms.body)
        assertEquals(100L, sms.timestampMillis)
        val smsQuery = provider.queries.first { it.uri.toString() == "content://sms" }
        assertEquals("_id IN (?)", smsQuery.selection)
        assertEquals(listOf("7"), smsQuery.selectionArgs)
        val mmsQuery = provider.queries.first { it.uri.toString() == "content://mms" }
        assertEquals("_id IN (?)", mmsQuery.selection)
        assertEquals(listOf("5"), mmsQuery.selectionArgs)
    }

    @Test
    fun `loadByKeys with no valid keys makes no provider queries`() {
        val hits = source.loadByKeys(setOf("garbage", "sms-x"))

        assertTrue(hits.isEmpty())
        assertTrue(provider.queries.isEmpty())
    }
}
