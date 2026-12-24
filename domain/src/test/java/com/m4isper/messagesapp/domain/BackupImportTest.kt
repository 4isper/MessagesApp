package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.parseBackupFile
import com.m4isper.messagesapp.domain.backup.unescapeXml
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupFormat
import com.m4isper.messagesapp.domain.model.BackupImportResult
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackupImportTest {
    private class RecordingRepository(
        private val result: ImportWriteResult = ImportWriteResult(imported = 0, duplicates = 0, failed = 0),
    ) : ConversationRepository {
        var imported: List<BackupMessage>? = null

        override fun observeConversations(): Flow<List<ConversationSummary>> = emptyFlow()

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesByKeys(keys: Set<String>): List<SearchMessageHit> = emptyList()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = emptyList()

        override suspend fun importMessages(messages: List<BackupMessage>): ImportWriteResult {
            imported = messages
            return result
        }

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    @Test
    fun `own export round trips through parser`() {
        val source =
            listOf(
                BackupMessage("+79990001122", "Привет, \"мир\"!\nСтрока \\ слэш", 1_700_000_000_000L, false, true),
                BackupMessage("+79990001122", "Ответ \t с табуляцией", 1_700_000_060_000L, true, true),
            )

        val parsed = requireNotNull(parseBackupFile(buildBackupJson(source, 42L)))

        assertEquals(BackupFormat.JSON, parsed.format)
        assertEquals(source, parsed.messages)
        assertEquals(0, parsed.skipped)
    }

    @Test
    fun `json imports mms and skips malformed messages`() {
        val json =
            """
            {"version":1,"messages":[
              {"address":"+79001112233","body":"ok","timestampMillis":1000,"outgoing":false,"read":true},
              {"address":"+79001112233","body":"media","timestampMillis":2000,"outgoing":false,"read":true,"mms":true},
              {"address":"","body":"no address","timestampMillis":3000,"outgoing":false,"read":false},
              {"address":"+79001112233","body":"no time","outgoing":false,"read":false}
            ]}
            """.trimIndent()

        val parsed = requireNotNull(parseBackupFile(json))

        assertEquals(2, parsed.messages.size)
        assertEquals("ok", parsed.messages[0].body)
        val mms = parsed.messages[1]
        assertTrue(mms.isMms)
        assertEquals("media", mms.body)
        assertTrue(mms.attachments.isEmpty())
        assertEquals(2, parsed.skipped)
    }

    @Test
    fun `mms with attachments round trips through parser`() {
        val source =
            listOf(
                BackupMessage(
                    address = "+79990003344",
                    body = "Фото\nСмотри",
                    timestampMillis = 1_700_000_000_000L,
                    outgoing = false,
                    read = true,
                    isMms = true,
                    attachments =
                        listOf(
                            BackupAttachment("image/jpeg", "photo.jpg", dataBase64 = "AQID"),
                            BackupAttachment("audio/amr", ""),
                        ),
                ),
            )

        val parsed = requireNotNull(parseBackupFile(buildBackupJson(source, 42L)))

        assertEquals(source, parsed.messages)
        assertEquals(0, parsed.skipped)
    }

    @Test
    fun `malformed attachment entries are dropped but the mms stays`() {
        val json =
            """
            {"version":1,"messages":[
              {"address":"+79001112233","body":"media","timestampMillis":2000,"outgoing":false,"read":true,
               "mms":true,"attachments":[{"name":"no-type.jpg"},{"contentType":"image/jpeg","name":"ok.jpg"},
               {"contentType":"audio/amr","data":"AQID"},"oops"]}
            ]}
            """.trimIndent()

        val parsed = requireNotNull(parseBackupFile(json))

        val attachments = parsed.messages.single().attachments
        assertEquals(2, attachments.size)
        assertEquals(BackupAttachment("image/jpeg", "ok.jpg", dataBase64 = null), attachments[0])
        assertEquals(BackupAttachment("audio/amr", "", dataBase64 = "AQID"), attachments[1])
        assertEquals(0, parsed.skipped)
    }

    @Test
    fun `invalid json is not recognized`() {
        assertNull(parseBackupFile("""{"messages": [{"address":"1"}"""))
        assertNull(parseBackupFile("""{"messages":[], "oops": }"""))
        assertNull(parseBackupFile("""{"other":1}"""))
    }

    @Test
    fun `sms backup and restore xml imports sms and counts mms and broken rows`() {
        val xml =
            """
            <?xml version='1.0' encoding='UTF-8' standalone='yes' ?>
            <smses count="3" backup_set="x">
              <sms protocol="0" address="+79990001122" date="1700000000000" type="1" subject="null"
                   body="Код &lt;b&gt; 1234 &amp; &#1055;&#x440;&#x438;&#x432;&#x435;&#x442;" read="0" status="-1" />
              <sms protocol="0" address="+79990001122" date="1700000060000" type="2" body="I&apos;m out &quot;now&quot;" read="1" />
              <sms protocol="0" address="" date="1700000070000" type="1" body="broken" read="1" />
              <mms date="1700000080000" msg_box="1" />
            </smses>
            """.trimIndent()

        val parsed = requireNotNull(parseBackupFile(xml))

        assertEquals(BackupFormat.SMS_BACKUP_XML, parsed.format)
        assertEquals(2, parsed.messages.size)
        assertEquals(2, parsed.skipped)
        val incoming = parsed.messages[0]
        assertEquals("+79990001122", incoming.address)
        assertEquals("Код <b> 1234 & Привет", incoming.body)
        assertEquals(1_700_000_000_000L, incoming.timestampMillis)
        assertFalse(incoming.outgoing)
        assertFalse(incoming.read)
        val outgoing = parsed.messages[1]
        assertEquals("I'm out \"now\"", outgoing.body)
        assertTrue(outgoing.outgoing)
        assertTrue(outgoing.read)
    }

    @Test
    fun `xml with gsm smiley pipe and greater than in quoted body stays intact`() {
        val xml =
            """<smses><sms address="555" date="5" type="1" body="a > b | c" read="1" /></smses>"""

        val parsed = requireNotNull(parseBackupFile(xml))

        assertEquals("a > b | c", parsed.messages.single().body)
    }

    @Test
    fun `xml without smses root is not recognized`() {
        assertNull(parseBackupFile("<html><sms/></html>"))
        assertNull(parseBackupFile("plain text"))
    }

    @Test
    fun `entity decoder handles named decimal and hex references`() {
        assertEquals(
            "a < b & c > d \"e\" 'f' Привет 😀",
            unescapeXml(
                "a &lt; b &amp; c &gt; d &quot;e&quot; &apos;f&apos; " +
                    "&#1055;&#x440;&#x438;&#x432;&#x435;&#x442; &#x1F600;",
            ),
        )
        assertEquals("&unknown; & bad", unescapeXml("&unknown; & bad"))
        assertEquals("&amp;", unescapeXml("&amp;amp;"))
    }

    @Test
    fun `import use case reports counts and format`() =
        runTest {
            val repository = RecordingRepository(ImportWriteResult(imported = 2, duplicates = 1, failed = 0))
            val useCase = ImportBackupUseCase(repository)
            val json =
                """{"version":1,"messages":[
              {"address":"1","body":"a","timestampMillis":10,"outgoing":false,"read":true},
              {"address":"2","body":"b","timestampMillis":20,"outgoing":true,"read":true},
              {"address":"3","body":"c","timestampMillis":30,"outgoing":false,"read":false,"mms":true}
            ]}"""

            val result = useCase(json)

            assertEquals(3, repository.imported?.size)
            assertEquals(
                BackupImportResult(BackupFormat.JSON, imported = 2, duplicates = 1, skipped = 0, failed = 0),
                result,
            )
        }

    @Test
    fun `import use case leaves repository untouched for unrecognized file`() =
        runTest {
            val repository = RecordingRepository()
            val result = ImportBackupUseCase(repository)("not a backup")

            assertFalse(result.recognized)
            assertFalse(result.format != null)
            assertNull(repository.imported)
        }
}
