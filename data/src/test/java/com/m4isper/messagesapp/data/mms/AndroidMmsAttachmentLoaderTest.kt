package com.m4isper.messagesapp.data.mms

import android.net.Uri
import android.provider.OpenableColumns
import com.m4isper.messagesapp.data.testing.FakeProvider
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.MmsQuality
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
class AndroidMmsAttachmentLoaderTest {
    private val context = RuntimeEnvironment.getApplication()
    private val provider: FakeProvider = registerFakeProvider("attachments")
    private val loader = AndroidMmsAttachmentLoader(context)

    @Before
    fun setUp() {
        provider.onQuery = { cursorOf(mapOf(OpenableColumns.DISPLAY_NAME to "doc.pdf")) }
    }

    private fun uri(path: String): Uri = Uri.parse("content://attachments/$path")

    @Test
    fun `regular file is loaded with mime and display name`() =
        runTest {
            provider.onGetType = { "application/pdf" }
            val bytes = byteArrayOf(10, 20, 30)
            shadowOf(context.contentResolver).registerInputStream(uri("doc"), ByteArrayInputStream(bytes))

            val result = loader.load(uri("doc").toString(), MmsQuality.STANDARD)

            val loaded = result as MmsAttachmentLoad.Loaded
            assertEquals("application/pdf", loaded.attachment.contentType)
            assertEquals("doc.pdf", loaded.attachment.fileName)
            assertArrayEquals(bytes, loaded.attachment.data)
        }

    @Test
    fun `unknown mime type falls back to octet stream`() =
        runTest {
            provider.onGetType = { null }
            provider.onQuery = { cursorOf(mapOf(OpenableColumns.DISPLAY_NAME to "blob.zzzunknownext")) }
            shadowOf(context.contentResolver).registerInputStream(uri("blob"), ByteArrayInputStream(byteArrayOf(1)))

            val result = loader.load(uri("blob").toString(), MmsQuality.STANDARD)

            val loaded = result as MmsAttachmentLoad.Loaded
            assertEquals("application/octet-stream", loaded.attachment.contentType)
            assertEquals("blob.zzzunknownext", loaded.attachment.fileName)
        }

    @Test
    fun `oversized file is rejected`() =
        runTest {
            provider.onGetType = { "application/octet-stream" }
            val huge = ByteArray(1024 * 1024 + 1)
            shadowOf(context.contentResolver).registerInputStream(uri("huge"), ByteArrayInputStream(huge))

            assertEquals(MmsAttachmentLoad.TooLarge, loader.load(uri("huge").toString(), MmsQuality.STANDARD))
        }

    @Test
    fun `empty file is rejected`() =
        runTest {
            provider.onGetType = { "text/plain" }
            shadowOf(context.contentResolver).registerInputStream(uri("empty"), ByteArrayInputStream(ByteArray(0)))

            assertEquals(MmsAttachmentLoad.Failed, loader.load(uri("empty").toString(), MmsQuality.STANDARD))
        }

    @Test
    fun `broken image fails without crashing`() =
        runTest {
            provider.onGetType = { "image/png" }

            val result = loader.load(uri("broken").toString(), MmsQuality.STANDARD)

            assertTrue(result is MmsAttachmentLoad.Failed)
        }
}
