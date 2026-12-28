package com.m4isper.messagesapp.data.repository

import android.Manifest
import android.database.Cursor
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.sms.LocalReadStore
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsImportDataSource
import com.m4isper.messagesapp.data.sms.SmsKeyLookupDataSource
import com.m4isper.messagesapp.data.sms.SmsReaderDataSource
import com.m4isper.messagesapp.data.sms.SmsSearchDataSource
import com.m4isper.messagesapp.data.sms.SmsWriterDataSource
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ConversationRepositoryImplTest {
    private val application = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("sms", "mms", "mms-sms", "com.android.contacts")
    private val localReadStore = LocalReadStore(application)
    private val repository =
        ConversationRepositoryImpl(
            context = application,
            reader = SmsReaderDataSource(application),
            search = SmsSearchDataSource(application),
            keyLookup = SmsKeyLookupDataSource(application),
            writer = SmsWriterDataSource(application),
            importer = SmsImportDataSource(application),
            contacts = ContactsLookupDataSource(application),
            localReadStore = localReadStore,
        )

    @Before
    fun setUpProvider() {
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://mms-sms/conversations?simple=true" ->
                    cursorOf(
                        mapOf(
                            SmsColumns.ID to 1L,
                            SmsColumns.DATE to 300L,
                            SmsColumns.MESSAGE_COUNT to 2,
                            SmsColumns.SNIPPET to "Свежее",
                            SmsColumns.RECIPIENT_IDS to "10 10 11",
                        ),
                        mapOf(
                            SmsColumns.ID to 2L,
                            SmsColumns.DATE to 200L,
                            SmsColumns.MESSAGE_COUNT to 0,
                            SmsColumns.SNIPPET to "",
                            SmsColumns.RECIPIENT_IDS to "12",
                        ),
                        mapOf(
                            SmsColumns.ID to 3L,
                            SmsColumns.DATE to 100L,
                            SmsColumns.MESSAGE_COUNT to 1,
                            SmsColumns.SNIPPET to "Старое",
                            SmsColumns.RECIPIENT_IDS to "13",
                        ),
                    )
                "content://mms-sms/canonical-addresses" ->
                    cursorOf(
                        mapOf(SmsColumns.CANONICAL_ID to 10L, SmsColumns.CANONICAL_ADDRESS to "+79990000010"),
                        mapOf(SmsColumns.CANONICAL_ID to 11L, SmsColumns.CANONICAL_ADDRESS to "+79990000011"),
                        mapOf(SmsColumns.CANONICAL_ID to 12L, SmsColumns.CANONICAL_ADDRESS to "+79990000012"),
                        mapOf(SmsColumns.CANONICAL_ID to 13L, SmsColumns.CANONICAL_ADDRESS to "+79990000013"),
                    )
                "content://sms" ->
                    cursorOf(
                        mapOf(SmsColumns.ID to 1L, SmsColumns.THREAD_ID to 1L),
                        mapOf(SmsColumns.ID to 2L, SmsColumns.THREAD_ID to 3L),
                    )
                "content://mms" -> cursorOf(mapOf(SmsColumns.ID to 3L, SmsColumns.THREAD_ID to 1L))
                else -> contactsAnswer(call.uri.toString(), call.uri.lastPathSegment)
            }
        }
    }

    @Test
    fun `conversations drop empty threads and resolve participants and unread counts`() =
        runBlocking {
            shadowOf(application).grantPermissions(Manifest.permission.READ_CONTACTS)

            val list = repository.observeConversations().first()

            assertEquals(listOf(1L, 3L), list.map { it.threadId })
            val first = list[0]
            assertEquals(
                listOf(
                    Participant(
                        address = "+79990000010",
                        contactId = 5L,
                        displayName = "Иван",
                        photoUri = "content://photo/5",
                    ),
                    Participant(address = "+79990000011"),
                ),
                first.participants,
            )
            assertEquals("Свежее", first.snippet)
            assertEquals(300L, first.dateMillis)
            assertEquals(2, first.unreadCount)
            assertEquals(2, first.messageCount)
            val second = list[1]
            assertEquals(listOf(Participant(address = "+79990000013")), second.participants)
            assertEquals(1, second.unreadCount)
            assertEquals(1, second.messageCount)
        }

    @Test
    fun `invalidate reloads shared list for active subscriber after permissions granted`() =
        runBlocking {
            // До выдачи разрешения провайдер отвечает SecurityException: кэшируется пустой список.
            provider.onQuery = { throw SecurityException("no permission") }
            val latest = MutableStateFlow<List<ConversationSummary>?>(null)
            val collector =
                launch(Dispatchers.Default) {
                    repository.observeConversations().collect { list -> latest.value = list }
                }
            val empty = withTimeout(5_000) { latest.filterNotNull().first() }
            assertEquals(emptyList<ConversationSummary>(), empty)

            // Разрешение выдано: провайдер отвечает, но сам о изменениях не сообщает.
            provider.onQuery = { call ->
                when (call.uri.toString()) {
                    "content://mms-sms/conversations?simple=true" ->
                        cursorOf(
                            mapOf(
                                SmsColumns.ID to 1L,
                                SmsColumns.DATE to 300L,
                                SmsColumns.MESSAGE_COUNT to 2,
                                SmsColumns.SNIPPET to "Свежее",
                                SmsColumns.RECIPIENT_IDS to "10",
                            ),
                        )
                    "content://mms-sms/canonical-addresses" ->
                        cursorOf(mapOf(SmsColumns.CANONICAL_ID to 10L, SmsColumns.CANONICAL_ADDRESS to "+79990000010"))
                    "content://sms", "content://mms" -> cursorOf()
                    else -> null
                }
            }
            repository.invalidateConversations()

            val loaded =
                withTimeout(5_000) {
                    latest.filterNotNull().first { list -> list.isNotEmpty() }
                }
            assertEquals(listOf(1L), loaded.map { it.threadId })
            collector.cancel()
        }

    @Test
    fun `concurrent observers share a single conversation load`() =
        runBlocking {
            coroutineScope {
                val first = async { repository.observeConversations().first() }
                val second = async { repository.observeConversations().first() }
                first.await()
                second.await()
            }

            val loads = provider.queries.count { it.uri.toString() == "content://mms-sms/conversations?simple=true" }
            assertEquals(1, loads)
        }

    @Test
    fun `snapshot returns fresh list without subscribing to flow`() =
        runBlocking {
            val list = repository.loadConversationsSnapshot()

            assertEquals(listOf(1L, 3L), list.map { it.threadId })
            val loads = provider.queries.count { it.uri.toString() == "content://mms-sms/conversations?simple=true" }
            assertEquals(1, loads)
        }

    @Test
    fun `without contacts permission participants keep numbers`() =
        runBlocking {
            val list = repository.observeConversations().first()

            assertEquals(
                listOf(Participant(address = "+79990000010"), Participant(address = "+79990000011")),
                list.first().participants,
            )
            assertTrue(provider.queries.none { it.uri.toString().startsWith("content://com.android.contacts") })
        }

    @Test
    fun `mark read and delete conversation reach the provider`() =
        runBlocking {
            provider.onUpdate = { 1 }
            provider.onDelete = { 1 }

            repository.markRead(1L)
            val deleted = repository.deleteConversation(1L)

            assertTrue(deleted)
            assertEquals(listOf("content://sms", "content://mms"), provider.updates.map { it.uri.toString() })
            assertTrue(provider.updates.all { it.selectionArgs == listOf("1") })
            assertEquals(
                listOf("content://mms-sms/conversations/1", "content://sms", "content://mms"),
                provider.deletes.map { it.uri.toString() },
            )
        }

    @Test
    fun `mark read falls back to local state when provider denies write`() =
        runBlocking {
            provider.onUpdate = { throw SecurityException("not default sms app") }
            provider.onQuery = { call ->
                when {
                    call.uri.toString() == "content://sms" && call.selection == "thread_id = ?" ->
                        cursorOf(
                            mapOf(SmsColumns.ID to 1L, SmsColumns.READ to 0),
                            mapOf(SmsColumns.ID to 2L, SmsColumns.READ to 1),
                        )
                    call.uri.toString() == "content://mms" && call.selection == "thread_id = ?" -> cursorOf()
                    call.uri.toString() == "content://mms-sms/conversations?simple=true" ->
                        cursorOf(
                            mapOf(
                                SmsColumns.ID to 1L,
                                SmsColumns.DATE to 300L,
                                SmsColumns.MESSAGE_COUNT to 2,
                                SmsColumns.SNIPPET to "Свежее",
                                SmsColumns.RECIPIENT_IDS to "10",
                            ),
                        )
                    call.uri.toString() == "content://mms-sms/canonical-addresses" ->
                        cursorOf(
                            mapOf(SmsColumns.CANONICAL_ID to 10L, SmsColumns.CANONICAL_ADDRESS to "+79990000010"),
                        )
                    call.uri.toString() == "content://sms" ->
                        cursorOf(mapOf(SmsColumns.ID to 1L, SmsColumns.THREAD_ID to 1L))
                    call.uri.toString() == "content://mms" -> cursorOf()
                    else -> null
                }
            }

            repository.markRead(1L)

            val unread =
                repository
                    .observeConversations()
                    .first()
                    .single()
                    .unreadCount
            assertEquals(0, unread)
            assertEquals(mapOf("sms-1" to 1L), localReadStore.state.value.readThreads)
        }

    @Test
    fun `mark unread falls back to local override when provider denies write`() =
        runBlocking {
            provider.onUpdate = { throw SecurityException("not default sms app") }
            provider.onQuery = { call ->
                when {
                    call.uri.toString() == "content://sms" && call.selection == "thread_id = ?" ->
                        if (call.projection == listOf(SmsColumns.ID, SmsColumns.READ)) {
                            cursorOf(mapOf(SmsColumns.ID to 2L, SmsColumns.READ to 1))
                        } else {
                            cursorOf(mapOf(SmsColumns.ID to 2L))
                        }
                    call.uri.toString() == "content://mms" -> cursorOf()
                    call.uri.toString() == "content://mms-sms/conversations?simple=true" ->
                        cursorOf(
                            mapOf(
                                SmsColumns.ID to 1L,
                                SmsColumns.DATE to 300L,
                                SmsColumns.MESSAGE_COUNT to 1,
                                SmsColumns.SNIPPET to "Свежее",
                                SmsColumns.RECIPIENT_IDS to "10",
                            ),
                        )
                    call.uri.toString() == "content://mms-sms/canonical-addresses" ->
                        cursorOf(
                            mapOf(SmsColumns.CANONICAL_ID to 10L, SmsColumns.CANONICAL_ADDRESS to "+79990000010"),
                        )
                    else -> null
                }
            }

            repository.markUnread(1L)

            assertEquals(mapOf("sms-2" to 1L), localReadStore.state.value.unreadThreads)
            val unread =
                repository
                    .observeConversations()
                    .first()
                    .single()
                    .unreadCount
            assertEquals(1, unread)
        }

    @Test
    fun `delete conversation returns false when provider denies deletion`() =
        runBlocking {
            provider.onDelete = { throw SecurityException("denied") }

            assertFalse(repository.deleteConversation(1L))
        }

    private fun contactsAnswer(
        uri: String,
        lastPathSegment: String?,
    ): Cursor? =
        if (uri.startsWith("content://com.android.contacts/phone_lookup")) {
            if (lastPathSegment?.endsWith("10") == true) {
                cursorOf(
                    mapOf(
                        "_id" to 5L,
                        "display_name" to "Иван",
                        "photo_uri" to "content://photo/5",
                    ),
                )
            } else {
                cursorOf()
            }
        } else {
            null
        }
}
