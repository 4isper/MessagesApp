package com.m4isper.messagesapp.data.sms

import android.net.Uri
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.IncomingSmsPart
import com.m4isper.messagesapp.domain.model.SavedIncomingSms
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class IncomingSmsHandlerTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms")
    private val handler = IncomingSmsHandler(SmsWriterDataSource(context))
    private var nextId = 1

    @Before
    fun setUpProvider() {
        provider.onInsert = { _, _ ->
            val id = nextId++
            Uri.parse("content://sms/$id")
        }
        provider.onQuery = { call ->
            val id = call.uri.lastPathSegment?.toLongOrNull() ?: 0L
            cursorOf(mapOf(SmsColumns.THREAD_ID to 100L + id))
        }
    }

    @Test
    fun `multipart parts are joined into one message`() =
        runBlocking {
            val saved =
                handler.save(
                    listOf(
                        IncomingSmsPart(ADDRESS, "При", 1_000L, subscriptionId = 2),
                        IncomingSmsPart(ADDRESS, "вет", 1_000L, subscriptionId = 2),
                    ),
                )

            assertEquals(
                listOf(
                    SavedIncomingSms(threadId = 101L, address = ADDRESS, body = "Привет", subscriptionId = 2),
                ),
                saved,
            )
            val values = requireNotNull(provider.inserts.single().values)
            assertEquals("Привет", values.getAsString(SmsColumns.BODY))
            assertEquals(2, values.getAsInteger(SmsColumns.SUB_ID))
            assertEquals(0, values.getAsInteger(SmsColumns.READ))
        }

    @Test
    fun `parts with different time or address become separate messages`() =
        runBlocking {
            val saved =
                handler.save(
                    listOf(
                        IncomingSmsPart(ADDRESS, "Раз", 1_000L, null),
                        IncomingSmsPart(ADDRESS, "Два", 2_000L, null),
                        IncomingSmsPart(OTHER_ADDRESS, "Три", 1_000L, null),
                    ),
                )

            assertEquals(
                listOf(
                    SavedIncomingSms(101L, ADDRESS, "Раз"),
                    SavedIncomingSms(102L, ADDRESS, "Два"),
                    SavedIncomingSms(103L, OTHER_ADDRESS, "Три"),
                ),
                saved,
            )
            assertEquals(listOf(1_000L, 2_000L, 1_000L), provider.inserts.map { it.values?.getAsLong(SmsColumns.DATE) })
        }

    @Test
    fun `message is skipped when the provider rejects the insert`() =
        runBlocking {
            provider.onInsert = { _, _ -> null }

            assertTrue(handler.save(listOf(IncomingSmsPart(ADDRESS, "Текст", 1_000L, null))).isEmpty())
        }

    @Test
    fun `message is skipped when the provider returns no thread id`() =
        runBlocking {
            provider.onQuery = { null }

            assertTrue(handler.save(listOf(IncomingSmsPart(ADDRESS, "Текст", 1_000L, null))).isEmpty())
        }

    private companion object {
        const val ADDRESS = "+79990001122"
        const val OTHER_ADDRESS = "+79990002233"
    }
}
