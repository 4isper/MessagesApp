package com.m4isper.messagesapp.presentation.scheduled

import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.ScheduledAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ScheduledAttachmentFilesTest {
    private val context = RuntimeEnvironment.getApplication()
    private val files = ScheduledAttachmentFiles(context)

    private fun draft(
        name: String = "photo.jpg",
        bytes: ByteArray = byteArrayOf(1, 2, 3),
    ) = MmsAttachmentDraft(contentType = "image/jpeg", fileName = name, data = bytes)

    @Test
    fun `saved attachment round trips bytes and remove deletes the folder`() {
        val saved = files.save("m1", listOf(draft())).single()
        val file = File(saved.filePath)

        assertTrue(file.isFile)
        assertEquals(3L, saved.sizeBytes)
        assertTrue(files.load(saved)!!.contentEquals(byteArrayOf(1, 2, 3)))

        files.remove("m1")

        assertFalse(file.exists())
        assertNull(files.load(saved))
    }

    @Test
    fun `prune orphans removes stale folders and files but keeps active attachments`() {
        val active = files.saveOne("active", draft("keep.jpg"))!!
        val extra = files.saveOne("active", draft("extra.jpg"))!!
        val orphanFolderFile = files.saveOne("stale", draft("old.jpg"))!!
        val activeDir = File(active.filePath).parentFile!!
        val orphanFile = File(activeDir, "0_removed.jpg").apply { writeBytes(byteArrayOf(9)) }

        files.pruneOrphans(mapOf("active" to setOf(active.filePath)))

        assertTrue(File(active.filePath).isFile)
        assertFalse(File(extra.filePath).exists())
        assertFalse(orphanFile.exists())
        assertFalse(File(orphanFolderFile.filePath).parentFile!!.exists())
    }

    @Test
    fun `load rejects files outside the scheduled attachments root`() {
        val outside = File(context.filesDir, "secret.txt").apply { writeBytes(byteArrayOf(7)) }
        val forged =
            ScheduledAttachment(
                contentType = "text/plain",
                fileName = "secret.txt",
                filePath = outside.absolutePath,
            )

        assertNull(files.load(forged))
    }
}
