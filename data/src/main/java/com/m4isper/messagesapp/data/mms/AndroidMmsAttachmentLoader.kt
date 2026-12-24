package com.m4isper.messagesapp.data.mms

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.Size
import android.webkit.MimeTypeMap
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.MmsAttachmentLoad
import com.m4isper.messagesapp.domain.model.MmsQuality
import com.m4isper.messagesapp.domain.repository.MmsAttachmentLoader
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

/**
 * Готовит вложение MMS из выбранного файла: картинки пережимает в JPEG
 * (не больше [MAX_IMAGE_DIMENSION] по длинной стороне), остальные файлы читает
 * как есть с ограничением размера. Всё локально, без сети.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AndroidMmsAttachmentLoader(
    private val context: Context,
) : MmsAttachmentLoader {
    override suspend fun load(
        uri: String,
        quality: MmsQuality,
    ): MmsAttachmentLoad =
        withContext(Dispatchers.IO) {
            val parsed = runCatching { Uri.parse(uri) }.getOrNull()
            val mime = parsed?.let(::resolveMimeType).orEmpty()
            when {
                parsed == null || mime.isEmpty() -> MmsAttachmentLoad.Failed
                mime.startsWith("image/") -> loadImage(parsed, quality)
                else -> loadFile(parsed, mime)
            }
        }

    private fun resolveMimeType(uri: Uri): String {
        val declared =
            context.contentResolver
                .getType(uri)
                ?.trim()
                ?.lowercase()
                .orEmpty()
        if (declared.isNotEmpty()) return declared
        val extension = displayName(uri).substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: FALLBACK_MIME
    }

    private fun displayName(uri: Uri): String =
        runCatching {
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).orEmpty().trim() else "" }
                .orEmpty()
        }.getOrDefault("")

    private fun loadImage(
        uri: Uri,
        quality: MmsQuality,
    ): MmsAttachmentLoad =
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap =
                ImageDecoder.decodeBitmap(
                    source,
                ) { decoder, info, _ -> configure(decoder, info.size, quality) }
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, output)
            bitmap.recycle()
            val bytes = output.toByteArray()
            when {
                bytes.isEmpty() -> MmsAttachmentLoad.Failed
                bytes.size > MAX_ATTACHMENT_BYTES -> MmsAttachmentLoad.TooLarge
                else -> {
                    MmsAttachmentLoad.Loaded(
                        MmsAttachmentDraft(
                            contentType = JPEG_MIME,
                            fileName = imageName(displayName(uri)),
                            data = bytes,
                        ),
                    )
                }
            }
        }.getOrElse { error ->
            Log.w(TAG, "Unable to decode image attachment", error)
            MmsAttachmentLoad.Failed
        }

    private fun configure(
        decoder: ImageDecoder,
        size: Size,
        quality: MmsQuality,
    ) {
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val largestSide = maxOf(size.width, size.height)
        if (largestSide > quality.maxDimension) {
            val scale = quality.maxDimension.toFloat() / largestSide
            decoder.setTargetSize(
                (size.width * scale).roundToInt().coerceAtLeast(1),
                (size.height * scale).roundToInt().coerceAtLeast(1),
            )
        }
    }

    private fun imageName(original: String): String {
        val stem = original.substringBeforeLast('.', original).trim()
        return if (stem.isEmpty()) DEFAULT_IMAGE_NAME else "$stem.jpg"
    }

    private fun loadFile(
        uri: Uri,
        mime: String,
    ): MmsAttachmentLoad =
        when (val read = readFile(uri)) {
            is ReadResult.Ok ->
                MmsAttachmentLoad.Loaded(
                    MmsAttachmentDraft(
                        contentType = mime,
                        fileName = displayName(uri).ifBlank { DEFAULT_FILE_NAME },
                        data = read.bytes,
                    ),
                )
            ReadResult.TooLarge -> MmsAttachmentLoad.TooLarge
            ReadResult.Failed -> MmsAttachmentLoad.Failed
        }

    private fun readFile(uri: Uri): ReadResult =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use(::readStream) ?: ReadResult.Failed
        }.getOrElse { error ->
            Log.w(TAG, "Unable to read attachment", error)
            ReadResult.Failed
        }

    private fun readStream(input: InputStream): ReadResult {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0
        var read = input.read(buffer)
        while (read >= 0) {
            total += read
            if (total > MAX_ATTACHMENT_BYTES) return ReadResult.TooLarge
            output.write(buffer, 0, read)
            read = input.read(buffer)
        }
        return if (total > 0) ReadResult.Ok(output.toByteArray()) else ReadResult.Failed
    }

    private sealed interface ReadResult {
        data class Ok(
            val bytes: ByteArray,
        ) : ReadResult

        data object TooLarge : ReadResult

        data object Failed : ReadResult
    }

    private companion object {
        const val TAG = "MmsAttachmentLoader"
        const val JPEG_MIME = "image/jpeg"
        const val FALLBACK_MIME = "application/octet-stream"
        const val DEFAULT_IMAGE_NAME = "image.jpg"
        const val DEFAULT_FILE_NAME = "file"
        const val BUFFER_SIZE = 16 * 1024
        const val MAX_ATTACHMENT_BYTES = 1024 * 1024
    }
}
