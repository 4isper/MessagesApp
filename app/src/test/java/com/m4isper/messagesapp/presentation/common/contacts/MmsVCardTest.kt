package com.m4isper.messagesapp.presentation.common.contacts

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.core.content.FileProvider
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.domain.model.VCard
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Полученная vCard-часть MMS: байты части ограничиваются по размеру и проверяются
 * на `BEGIN:VCARD`, копия ложится в кэш как `.vcf`, открывается через FileProvider.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MmsVCardTest {
    private val application = RuntimeEnvironment.getApplication()
    private val attachment = MmsAttachment(partId = 77L, contentType = "text/x-vcard", fileName = "Anna.vcf")
    private val vcardBytes = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Anna\r\nEND:VCARD\r\n".toByteArray()

    @Before
    fun setUp() {
        shadowOf(application).checkActivities(false)
        // FileProvider кэширует корни путей в статическом поле: у каждого Robolectric-теста
        // свой временный cacheDir, поэтому перед тестом сбрасываем кэш стратегий.
        FileProvider::class.java
            .getDeclaredField("sCache")
            .apply { isAccessible = true }
            .let { field -> (field.get(null) as MutableMap<*, *>).clear() }
    }

    @Test
    fun `prepare copies the part into a cached vcf and returns a provider uri`() {
        registerPart(vcardBytes)
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        val uri = runBlocking { prepareMmsVCard(activity, attachment) }

        assertNotNull(uri)
        assertEquals("${application.packageName}.mmsfiles", uri!!.authority)
        assertTrue(uri.toString().endsWith("/vcard_77.vcf"))
        val cached = File(application.cacheDir, "shared/vcard_77.vcf")
        assertTrue(cached.exists())
        assertEquals(vcardBytes.toList(), cached.readBytes().toList())
    }

    @Test
    fun `prepare accepts a vcard with a byte order mark`() {
        registerPart("\uFEFFBEGIN:VCARD\r\nFN:Anna\r\nEND:VCARD\r\n".toByteArray())

        assertNotNull(runBlocking { prepareMmsVCard(application, attachment) })
    }

    @Test
    fun `prepare reads a vcard stored inline in the part text column`() {
        Robolectric.setupContentProvider(InlinePartProvider::class.java, "mms")

        val uri = runBlocking { prepareMmsVCard(application, attachment) }

        assertNotNull(uri)
        assertEquals(INLINE_V_CARD, File(application.cacheDir, "shared/vcard_77.vcf").readText())
    }

    @Test
    fun `prepare rejects bytes that are not a vcard`() =
        runBlocking {
            registerPart("not a card".toByteArray())

            assertNull(prepareMmsVCard(application, attachment))
            assertFalse(File(application.cacheDir, "shared/vcard_77.vcf").exists())
        }

    @Test
    fun `prepare rejects a vcard larger than the limit`() =
        runBlocking {
            registerPart("BEGIN:VCARD".toByteArray() + ByteArray(MAX_V_CARD_BYTES))

            assertNull(prepareMmsVCard(application, attachment))
        }

    @Test
    fun `open mms vcard starts a view with the vcard type and read grant`() {
        registerPart(vcardBytes)
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        val opened = runBlocking { openMmsVCard(activity, attachment) }

        assertTrue(opened)
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(VCard.MIME_TYPE, started.type)
        assertEquals("${application.packageName}.mmsfiles", started.data?.authority)
        assertTrue(started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(started.data, started.clipData?.getItemAt(0)?.uri)
    }

    @Test
    fun `open mms vcard fails without a readable part`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        val opened = runBlocking { openMmsVCard(activity, attachment) }

        assertFalse(opened)
        assertNull(shadowOf(activity).peekNextStartedActivity())
    }

    private fun registerPart(bytes: ByteArray) {
        shadowOf(application.contentResolver)
            .registerInputStream(Uri.parse("content://mms/part/77"), ByteArrayInputStream(bytes))
    }
}

/** Провайдер части MMS, у которой vCard лежит в колонке `text`, а не в файле. */
internal class InlinePartProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor = MatrixCursor(arrayOf("text")).apply { addRow(arrayOf(INLINE_V_CARD)) }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

private const val INLINE_V_CARD = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Inline\r\nEND:VCARD\r\n"
