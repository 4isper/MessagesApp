package com.m4isper.messagesapp.data.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.m4isper.messagesapp.data.sms.SmsColumns
import com.m4isper.messagesapp.data.sms.SmsUris
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.model.PhotoCompressionResult
import com.m4isper.messagesapp.domain.util.ignoreFailure
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Пакетное пережатие фото-частей MMS: декодирует картинку, масштабирует до
 * длинной стороны пресета и кодирует JPEG. Часть заменяется только если новый
 * файл заметно меньше; новая строка вставляется до удаления старой, чтобы при
 * сбое не потерять вложение.
 */
internal class MmsPhotoCompressor(
    private val resolver: ContentResolver,
) {
    private data class ImagePart(
        val id: Long,
        val mmsId: Long,
        val name: String,
        val contentLocation: String,
        val contentId: String,
    )

    private sealed interface PhotoOutcome {
        data class Saved(
            val savedBytes: Long,
        ) : PhotoOutcome

        data object Skipped : PhotoOutcome

        data object Failed : PhotoOutcome
    }

    fun compress(
        quality: MmsQuality,
        olderThanMillis: Long? = null,
    ): PhotoCompressionResult {
        val oldIds = olderThanMillis?.let(::oldMmsIds)
        var compressed = 0
        var savedBytes = 0L
        var failed = 0
        imageParts(oldIds).forEach { part ->
            when (val outcome = compressPart(part, quality)) {
                is PhotoOutcome.Saved -> {
                    compressed++
                    savedBytes += outcome.savedBytes
                }
                PhotoOutcome.Skipped -> Unit
                PhotoOutcome.Failed -> failed++
            }
        }
        return PhotoCompressionResult(compressed = compressed, savedBytes = savedBytes, failed = failed)
    }

    private fun imageParts(mmsIds: Set<Long>?): List<ImagePart> {
        val parts = mutableListOf<ImagePart>()
        querySafely(
            SmsUris.MMS_PART,
            arrayOf(SmsColumns.ID, PART_MID, PART_CT, PART_NAME, PART_CL, PART_CID),
        ) { cursor ->
            while (cursor.moveToNext()) {
                val mmsId = cursor.getLong(COL_MID)
                val contentType = cursor.getString(COL_CT).orEmpty()
                val matches = contentType.startsWith("image/") && (mmsIds == null || mmsId in mmsIds)
                if (matches) {
                    parts +=
                        ImagePart(
                            id = cursor.getLong(COL_ID),
                            mmsId = mmsId,
                            name = cursor.getString(COL_NAME).orEmpty(),
                            contentLocation = cursor.getString(COL_CL).orEmpty(),
                            contentId = cursor.getString(COL_CID).orEmpty(),
                        )
                }
            }
        }
        return parts
    }

    /** id MMS старше порога: дата в провайдере хранится в секундах эпохи. */
    private fun oldMmsIds(cutoffMillis: Long): Set<Long> {
        val ids = mutableSetOf<Long>()
        ignoreFailure {
            resolver.query(SmsUris.MMS, arrayOf(SmsColumns.ID, COLUMN_DATE), null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val dateSeconds = cursor.getLong(1)
                    if (dateSeconds > 0 && dateSeconds * MILLIS_PER_SECOND <= cutoffMillis) ids += cursor.getLong(0)
                }
            }
        }
        return ids
    }

    private fun compressPart(
        part: ImagePart,
        quality: MmsQuality,
    ): PhotoOutcome {
        val original = partBytes(part.id)
        val reencoded = if (original.size > MIN_PHOTO_BYTES) compressImage(original, quality) else null
        if (reencoded == null) return PhotoOutcome.Skipped
        val saved = original.size.toLong() - reencoded.size
        val shrinksEnough = saved >= MIN_SAVING_BYTES && reencoded.size <= original.size * MAX_REPLACED_PERCENT / 100
        return when {
            !shrinksEnough -> PhotoOutcome.Skipped
            replacePart(part, reencoded) -> PhotoOutcome.Saved(saved)
            else -> PhotoOutcome.Failed
        }
    }

    private fun compressImage(
        bytes: ByteArray,
        quality: MmsQuality,
    ): ByteArray? =
        runCatching {
            val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
            val bitmap =
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val longest = maxOf(info.size.width, info.size.height)
                    if (longest > quality.maxDimension) {
                        val scale = quality.maxDimension.toFloat() / longest
                        val width = (info.size.width * scale).roundToInt().coerceAtLeast(1)
                        val height = (info.size.height * scale).roundToInt().coerceAtLeast(1)
                        decoder.setTargetSize(width, height)
                    }
                }
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, output)
            bitmap.recycle()
            output.toByteArray()
        }.getOrNull()

    private fun replacePart(
        part: ImagePart,
        bytes: ByteArray,
    ): Boolean {
        val created = runCatching { createPart(part, bytes) }.getOrNull()
        val replaced =
            created != null &&
                runCatching { resolver.delete(ContentUris.withAppendedId(SmsUris.MMS_PART, part.id), null, null) }
                    .getOrDefault(0) > 0
        if (!replaced && created != null) ignoreFailure { resolver.delete(created, null, null) }
        return replaced
    }

    private fun createPart(
        part: ImagePart,
        bytes: ByteArray,
    ): Uri? {
        val values =
            ContentValues().apply {
                put(PART_CT, "image/jpeg")
                if (part.name.isNotBlank()) put(PART_NAME, part.name)
                if (part.contentLocation.isNotBlank()) put(PART_CL, part.contentLocation)
                if (part.contentId.isNotBlank()) put(PART_CID, part.contentId)
            }
        val newUri = resolver.insert(Uri.parse("content://mms/${part.mmsId}/part"), values) ?: return null
        val written =
            runCatching {
                resolver.openOutputStream(newUri)?.use { output -> output.write(bytes) } != null
            }.getOrDefault(false)
        if (!written) ignoreFailure { resolver.delete(newUri, null, null) }
        return newUri.takeIf { written }
    }

    private fun partBytes(partId: Long): ByteArray {
        val uri = ContentUris.withAppendedId(SmsUris.MMS_PART, partId)
        return runCatching { resolver.openInputStream(uri)?.use { stream -> stream.readBytes() } ?: ByteArray(0) }
            .getOrDefault(ByteArray(0))
    }

    private fun querySafely(
        uri: Uri,
        projection: Array<String>,
        onCursor: (android.database.Cursor) -> Unit,
    ) {
        ignoreFailure { resolver.query(uri, projection, null, null, null)?.use(onCursor) }
    }

    private companion object {
        const val COL_ID = 0
        const val COL_MID = 1
        const val COL_CT = 2
        const val COL_NAME = 3
        const val COL_CL = 4
        const val COL_CID = 5
        const val COLUMN_DATE = "date"
        const val MILLIS_PER_SECOND = 1000L
        const val PART_MID = "mid"
        const val PART_CT = "ct"
        const val PART_NAME = "name"
        const val PART_CL = "cl"
        const val PART_CID = "cid"
        const val MIN_PHOTO_BYTES = 40 * 1024
        const val MIN_SAVING_BYTES = 8 * 1024L
        const val MAX_REPLACED_PERCENT = 90
    }
}
