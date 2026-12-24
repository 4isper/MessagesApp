package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.buildBackupXml
import com.m4isper.messagesapp.domain.backup.readSmsBackupXml
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.usecase.BuildBackupJsonUseCase
import com.m4isper.messagesapp.domain.usecase.BuildBackupXmlUseCase
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackupXmlTest {
    private val sms =
        BackupMessage(
            address = "+79990001122",
            body = "Привет <друг> & \"цитата\"\nвторая строка",
            timestampMillis = 1_700_000_000_000L,
            outgoing = false,
            read = true,
        )
    private val mms =
        BackupMessage(
            address = "+79990002233",
            body = "Подпись",
            timestampMillis = 1_700_000_100_000L,
            outgoing = true,
            read = true,
            isMms = true,
            attachments =
                listOf(
                    BackupAttachment(
                        contentType = "image/jpeg",
                        fileName = "photo.jpg",
                        dataBase64 = "AQIDBA==",
                    ),
                ),
        )

    @Test
    fun `xml carries sms and mms in SMS Backup and Restore shape`() {
        val xml = buildBackupXml(listOf(sms, mms), exportedAtMillis = 1_800_000_000_000L)

        assertTrue(xml.startsWith("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>"))
        assertTrue(xml.contains("<smses count=\"2\" backup_set=\"MessagesApp\" backup_date=\"1800000000000\">"))
        assertTrue(xml.contains("address=\"+79990001122\""))
        assertTrue(xml.contains("body=\"Привет &lt;друг&gt; &amp; &quot;цитата&quot;&#10;вторая строка\""))
        assertTrue(xml.contains("read=\"1\""))
        assertTrue(xml.contains("<mms date=\"1700000100000\" msg_box=\"2\" read=\"1\" address=\"+79990002233\""))
        assertTrue(xml.contains("<part seq=\"-1\" ct=\"text/plain\""))
        assertTrue(xml.contains("text=\"Подпись\""))
        assertTrue(xml.contains("ct=\"image/jpeg\""))
        assertTrue(xml.contains("name=\"photo.jpg\""))
        assertTrue(xml.contains("data=\"AQIDBA==\""))
        assertTrue(xml.contains("<addr address=\"+79990002233\" type=\"151\" charset=\"106\" />"))
    }

    @Test
    fun `own xml reader restores exported sms with escapes and counts mms skipped`() {
        val xml = buildBackupXml(listOf(sms, mms), exportedAtMillis = 1_800_000_000_000L)

        val parsed = readSmsBackupXml(xml)

        assertNotNull(parsed)
        assertEquals(BackupFormat.SMS_BACKUP_XML, parsed?.format)
        assertEquals(1, parsed?.skipped)
        val restored = parsed?.messages?.single()
        assertEquals(sms.address, restored?.address)
        assertEquals(sms.body, restored?.body)
        assertEquals(sms.timestampMillis, restored?.timestampMillis)
        assertEquals(sms.outgoing, restored?.outgoing)
        assertEquals(sms.read, restored?.read)
    }

    @Test
    fun `empty export is still a valid smses document`() {
        val xml = buildBackupXml(emptyList(), exportedAtMillis = 1L)
        assertTrue(xml.contains("<smses count=\"0\""))
        assertEquals(0, readSmsBackupXml(xml)?.messages?.size)
        assertNull(readSmsBackupXml("no xml here"))
    }

    private inner class RecordingRepository : ConversationRepository {
        var requestedThreads: Set<Long>? = null
        var calls = 0
        val messages = listOf(sms)

        override fun observeConversations() =
            emptyFlow<List<com.m4isper.messagesapp.domain.model.ConversationSummary>>()

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ) = emptyList<com.m4isper.messagesapp.domain.model.SearchMessageHit>()

        override suspend fun loadMessagesByKeys(keys: Set<String>) =
            emptyList<com.m4isper.messagesapp.domain.model.SearchMessageHit>()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = messages

        override suspend fun loadMessagesForBackup(threadIds: Set<Long>?): List<BackupMessage> {
            calls++
            requestedThreads = threadIds
            return messages
        }

        override suspend fun importMessages(messages: List<BackupMessage>) =
            com.m4isper.messagesapp.domain.model
                .ImportWriteResult(0, 0, 0)

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    @Test
    fun `export use cases pass the selected thread filter to the repository`() =
        runTest {
            val repository = RecordingRepository()
            val xml = BuildBackupXmlUseCase(repository)(setOf(5L, 9L))
            val json = BuildBackupJsonUseCase(repository)(setOf(9L))

            assertTrue(xml.contains("<sms "))
            assertTrue(json.contains("\"body\":\"Привет"))
            assertEquals(setOf(9L), repository.requestedThreads)
            assertEquals(2, repository.calls)
        }
}
