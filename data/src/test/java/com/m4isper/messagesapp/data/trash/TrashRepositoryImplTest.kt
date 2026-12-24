package com.m4isper.messagesapp.data.trash

import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TrashRepositoryImplTest {
    private class FakeConversationRepository : ConversationRepository {
        val imported = mutableListOf<List<BackupMessage>>()
        var importedResult = ImportWriteResult(imported = 1, duplicates = 0, failed = 0)
        var failImport = false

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
            if (failImport) throw SecurityException("denied")
            imported += messages
            return importedResult
        }

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }

    private val context = RuntimeEnvironment.getApplication()
    private val conversations = FakeConversationRepository()
    private val repo = TrashRepositoryImpl(context, conversations)
    private val now = 1_800_000_000_000L

    private fun messages() =
        listOf(
            BackupMessage("+79990001122", "Привет", now - 2_000L, outgoing = false, read = true),
            BackupMessage(
                address = "+79990001122",
                body = "Фото",
                timestampMillis = now - 1_000L,
                outgoing = true,
                read = true,
                isMms = true,
                attachments = listOf(BackupAttachment("image/jpeg", "photo.jpg", "AQID")),
            ),
        )

    @Test
    fun `saved chat appears in trash sorted newest first with preview`() =
        runTest {
            val first = repo.save("Анна", messages(), now)
            val second = repo.save("Борис", listOf(messages().first()), now + 1_000L)

            assertNotNull(first)
            assertNotNull(second)
            val entries = repo.observeEntries().first()
            assertEquals(listOf("Борис", "Анна"), entries.map { it.title })
            assertEquals(1, entries.first().messageCount)
            val anna = entries.last()
            assertEquals(2, anna.messageCount)
            assertEquals("Фото", anna.preview)
            assertEquals(now, anna.deletedAtMillis)
        }

    @Test
    fun `restore imports messages with attachments removes the entry and failed import keeps it`() =
        runTest {
            val id = repo.save("Анна", messages(), now)!!
            conversations.failImport = true
            assertFalse(repo.restore(id))
            assertEquals(1, repo.observeEntries().first().size)

            conversations.failImport = false
            assertTrue(repo.restore(id))
            val imported = conversations.imported.single()
            assertEquals(2, imported.size)
            assertEquals(
                "AQID",
                imported
                    .last()
                    .attachments
                    .single()
                    .dataBase64,
            )
            assertTrue(repo.observeEntries().first().isEmpty())
            assertFalse(repo.restore(id))
        }

    @Test
    fun `remove deletes an entry and prune drops only expired ones`() =
        runTest {
            val expired = repo.save("Старый", messages(), now - 31L * 24 * 60 * 60 * 1000)!!
            val fresh = repo.save("Свежий", messages(), now - 1_000L)!!

            repo.prune(now)
            assertEquals(listOf("Свежий"), repo.observeEntries().first().map { it.title })

            repo.remove(fresh)
            assertTrue(repo.observeEntries().first().isEmpty())
            assertFalse(repo.restore(expired))
        }
}
