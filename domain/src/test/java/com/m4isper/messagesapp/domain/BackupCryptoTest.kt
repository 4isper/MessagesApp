package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.backup.decryptBackup
import com.m4isper.messagesapp.domain.backup.encryptBackup
import com.m4isper.messagesapp.domain.backup.isEncryptedBackup
import com.m4isper.messagesapp.domain.backup.parseBackupFile
import com.m4isper.messagesapp.domain.model.BackupMessage
import com.m4isper.messagesapp.domain.usecase.ImportBackupUseCase
import com.m4isper.messagesapp.domain.usecase.buildBackupJson
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackupCryptoTest {
    private val backup =
        buildBackupJson(
            listOf(BackupMessage("+79990001122", "Секретный текст", 1_700_000_000_000L, false, true)),
            exportedAtMillis = 42L,
        )

    @Test
    fun `encrypted backup round trips with the same password`() {
        val encrypted = encryptBackup(backup, "correct horse")

        assertTrue(isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("Секретный текст"))
        assertFalse(isEncryptedBackup(backup))
        val decrypted = decryptBackup(encrypted, "correct horse")
        assertEquals(backup, decrypted)
        assertEquals(
            backup,
            parseBackupFile(requireNotNull(decrypted))?.let {
                buildBackupJson(it.messages, 42L)
            },
        )
    }

    @Test
    fun `each encryption uses fresh salt and iv`() {
        val first = encryptBackup(backup, "pw")
        val second = encryptBackup(backup, "pw")

        assertNotEquals(first, second)
        assertEquals(backup, decryptBackup(first, "pw"))
        assertEquals(backup, decryptBackup(second, "pw"))
    }

    @Test
    fun `wrong password and tampered payload return null`() {
        val encrypted = encryptBackup(backup, "pw")

        assertNull(decryptBackup(encrypted, "other"))
        assertNull(decryptBackup(encrypted.dropLast(4), "pw"))
        assertNull(decryptBackup(backup, "pw"))
        assertNull(decryptBackup("MESSAGESAPP-ENC-V1:bad", "pw"))
    }

    @Test
    fun `import use case asks for password and rejects a wrong one`() =
        runTest {
            val encrypted = encryptBackup(backup, "1234")
            val repository = RecordingRepository()
            val useCase = ImportBackupUseCase(repository)

            val withoutPassword = useCase(encrypted)
            assertTrue(withoutPassword.passwordRequired)
            assertNull(repository.imported)

            val wrong = useCase(encrypted, password = "0000")
            assertTrue(wrong.wrongPassword)
            assertNull(repository.imported)

            val ok = useCase(encrypted, password = "1234")
            assertEquals(1, ok.imported)
            assertEquals("Секретный текст", repository.imported?.single()?.body)
        }

    private class RecordingRepository : com.m4isper.messagesapp.domain.repository.ConversationRepository {
        var imported: List<BackupMessage>? = null

        override fun observeConversations() =
            kotlinx.coroutines.flow.emptyFlow<List<com.m4isper.messagesapp.domain.model.ConversationSummary>>()

        override suspend fun markRead(threadId: Long) = Unit

        override suspend fun markUnread(threadId: Long) = Unit

        override suspend fun searchMessages(
            query: String,
            limit: Int,
        ) = emptyList<com.m4isper.messagesapp.domain.model.SearchMessageHit>()

        override suspend fun loadMessagesByKeys(keys: Set<String>) =
            emptyList<com.m4isper.messagesapp.domain.model.SearchMessageHit>()

        override suspend fun loadMessagesForBackup(): List<BackupMessage> = emptyList()

        override suspend fun importMessages(
            messages: List<BackupMessage>,
        ): com.m4isper.messagesapp.domain.model.ImportWriteResult {
            imported = messages
            return com.m4isper.messagesapp.domain.model
                .ImportWriteResult(messages.size, 0, 0)
        }

        override suspend fun deleteConversation(threadId: Long): Boolean = true
    }
}
