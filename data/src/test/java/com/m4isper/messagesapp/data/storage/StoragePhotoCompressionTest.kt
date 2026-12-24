package com.m4isper.messagesapp.data.storage

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.m4isper.messagesapp.data.testing.cursorOf
import com.m4isper.messagesapp.data.testing.registerFakeProvider
import com.m4isper.messagesapp.domain.model.MmsQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class StoragePhotoCompressionTest {
    private val context = RuntimeEnvironment.getApplication()
    private val resolver: ContentResolver = context.contentResolver
    private val provider = registerFakeProvider("sms", "mms", "mms-sms")
    private val source = StorageDataSource(resolver)

    @Before
    fun setUp() {
        provider.onQuery = { call ->
            if (call.uri.toString() == "content://mms/part") {
                cursorOf(
                    listOf("_id", "mid", "ct", "name", "cl", "cid"),
                    mapOf(
                        "_id" to 101L,
                        "mid" to 5L,
                        "ct" to "image/png",
                        "name" to "photo.png",
                        "cl" to "photo",
                        "cid" to "<photo>",
                    ),
                )
            } else {
                null
            }
        }
    }

    private fun gradientPng(): ByteArray {
        val size = 1200
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = Color.rgb(x * 255 / size, y * 255 / size, (x + y) * 255 / (size * 2))
            }
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        return output.toByteArray()
    }

    @Test
    fun `large image part is re-encoded as smaller jpeg and replaces the old part`() {
        val original = gradientPng()
        assertTrue("test image should be larger than the skip threshold", original.size > 40 * 1024)
        shadowOf(resolver).registerInputStream(
            Uri.parse("content://mms/part/101"),
            ByteArrayInputStream(original),
        )
        val newPartUri = Uri.parse("content://mms/part/200")
        val written = ByteArrayOutputStream()
        shadowOf(resolver).registerOutputStream(newPartUri, written)
        provider.onInsert = { uri, values -> if (uri.toString() == "content://mms/5/part") newPartUri else null }
        provider.onDelete = { 1 }
        provider.onUpdate = { 1 }

        val result = source.compressMmsPhotos(MmsQuality.ECONOMY)

        assertEquals(1, result.compressed)
        assertEquals(0, result.failed)
        assertEquals(original.size.toLong() - written.size().toLong(), result.savedBytes)
        assertTrue(result.savedBytes > 0)
        val values = requireNotNull(provider.inserts.single().values)
        assertEquals("image/jpeg", values.getAsString("ct"))
        assertEquals("photo.png", values.getAsString("name"))
        assertEquals("photo", values.getAsString("cl"))
        assertEquals("<photo>", values.getAsString("cid"))
        assertEquals(listOf("content://mms/part/101"), provider.deletes.map { it.uri.toString() })
        val bytes = written.toByteArray()
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull(decoded)
        assertTrue(maxOf(decoded.width, decoded.height) <= MmsQuality.ECONOMY.maxDimension)
    }

    @Test
    fun `cutoff limits compression to mms older than the given moment`() {
        val original = gradientPng()
        shadowOf(resolver).registerInputStream(
            Uri.parse("content://mms/part/101"),
            ByteArrayInputStream(original),
        )
        val newPartUri = Uri.parse("content://mms/part/200")
        shadowOf(resolver).registerOutputStream(newPartUri, ByteArrayOutputStream())
        provider.onQuery = { call ->
            when (call.uri.toString()) {
                "content://mms/part" ->
                    cursorOf(
                        listOf("_id", "mid", "ct", "name", "cl", "cid"),
                        mapOf("_id" to 101L, "mid" to 5L, "ct" to "image/png", "name" to "old.png"),
                        mapOf("_id" to 102L, "mid" to 6L, "ct" to "image/png", "name" to "new.png"),
                    )
                "content://mms" ->
                    cursorOf(
                        listOf("_id", "date"),
                        mapOf("_id" to 5L, "date" to 1_000_000L),
                        mapOf("_id" to 6L, "date" to 9_000_000L),
                    )
                else -> null
            }
        }
        provider.onInsert = { uri, _ -> if (uri.toString() == "content://mms/5/part") newPartUri else null }
        provider.onDelete = { 1 }

        val result = source.compressMmsPhotos(MmsQuality.ECONOMY)

        assertEquals(1, result.compressed)
        assertEquals(listOf("content://mms/part/101"), provider.deletes.map { it.uri.toString() })
        assertEquals(
            "content://mms/5/part",
            provider.inserts
                .single()
                .uri
                .toString(),
        )
    }

    @Test
    fun `tiny photos are skipped without touching provider`() {
        shadowOf(resolver).registerInputStream(
            Uri.parse("content://mms/part/101"),
            ByteArrayInputStream(ByteArray(1024)),
        )

        val result = source.compressMmsPhotos(MmsQuality.STANDARD)

        assertEquals(0, result.compressed)
        assertEquals(0L, result.savedBytes)
        assertEquals(0, result.failed)
        assertTrue(provider.inserts.isEmpty())
        assertTrue(provider.deletes.isEmpty())
    }
}
