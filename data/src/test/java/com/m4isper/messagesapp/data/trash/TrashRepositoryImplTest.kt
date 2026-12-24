package com.m4isper.messagesapp.data.trash

import com.m4isper.messagesapp.data.flags.SharedPrefsConversationCustomizationStore
import com.m4isper.messagesapp.data.flags.SharedPrefsConversationFlagsStore
import com.m4isper.messagesapp.domain.model.BackupAttachment
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.ImportWriteResult
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        val conversations = MutableStateFlow<List<ConversationSummary>>(emptyList())

        override fun observeConversations(): Flow<List<ConversationSummary>> = conversations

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
    private val flagsStore = SharedPrefsConversationFlagsStore(context)
    private val customizationStore = SharedPrefsConversationCustomizationStore(context)
    private val repo = TrashRepositoryImpl(context, conversations, flagsStore, customizationStore)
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
            val first = repo.save("Анна", messages(), now, sourceThreadId = null)
            val second = repo.save("Борис", listOf(messages().first()), now + 1_000L, sourceThreadId = null)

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
            val id = repo.save("Анна", messages(), now, sourceThreadId = null)!!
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
            val expired = repo.save("Старый", messages(), now - 31L * 24 * 60 * 60 * 1000, sourceThreadId = null)!!
            val fresh = repo.save("Свежий", messages(), now - 1_000L, sourceThreadId = null)!!

            repo.prune(now)
            assertEquals(listOf("Свежий"), repo.observeEntries().first().map { it.title })

            repo.remove(fresh)
            assertTrue(repo.observeEntries().first().isEmpty())
            assertFalse(repo.restore(expired))
        }

    @Test
    fun `restore transfers local customization and flags to the new thread`() =
        runTest {
            val source = 7L
            val target = 77L
            customizationStore.setCustomization(source, ConversationCustomization("Семья", "Заметка", 2))
            val id = repo.save("+79990001122", messages(), now, sourceThreadId = source)!!
            assertEquals(
                "Семья",
                repo
                    .observeEntries()
                    .first()
                    .single()
                    .title,
            )
            flagsStore.setPinned(source, true)
            flagsStore.setMuted(source, true)
            flagsStore.setLocked(source, true)
            flagsStore.setSoundUri(source, "content://media/ringtone/1")
            flagsStore.setVibration(source, false)
            flagsStore.setAutoReply(source, enabled = false)
            flagsStore.setHidePreview(source, hidden = true)
            conversations.conversations.value =
                listOf(
                    ConversationSummary(
                        threadId = target,
                        participants = listOf(Participant(address = "+79990001122")),
                        snippet = "Привет",
                        dateMillis = now,
                        unreadCount = 0,
                        messageCount = 2,
                    ),
                )

            assertTrue(repo.restore(id))

            val flags = flagsStore.observeFlags().first()
            assertTrue(flags.isPinned(target))
            assertTrue(flags.isMuted(target))
            assertTrue(flags.isLocked(target))
            assertEquals("content://media/ringtone/1", flags.soundUri(target))
            assertTrue(flags.isVibrationOff(target))
            assertTrue(flags.isAutoReplyOff(target))
            assertTrue(flags.hidesPreview(target))
            // Старые флаги исходной ветки не остаются orphan-данными в prefs.
            assertFalse(flags.isPinned(source))
            assertFalse(flags.isMuted(source))
            assertFalse(flags.isLocked(source))
            assertNull(flags.soundUri(source))
            assertFalse(flags.isVibrationOff(source))
            assertFalse(flags.isAutoReplyOff(source))
            assertFalse(flags.hidesPreview(source))
            assertEquals(
                ConversationCustomization("Семья", "Заметка", 2),
                customizationStore.observeCustomizations().first()[target],
            )
            assertFalse(customizationStore.observeCustomizations().first().containsKey(source))
        }

    @Test
    fun `removeAll deletes every trashed chat at once`() =
        runTest {
            val first = repo.save("Анна", messages(), now, sourceThreadId = null)
            val second = repo.save("Борис", messages(), now + 1_000L, sourceThreadId = null)
            assertNotNull(first)
            assertNotNull(second)

            repo.removeAll()

            assertTrue(repo.observeEntries().first().isEmpty())
            val dir = java.io.File(context.filesDir, "trash")
            assertTrue(dir.listFiles().orEmpty().none { file -> file.name.endsWith(".json") })
        }
}
