package com.m4isper.messagesapp.presentation.chat.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Полноэкранный просмотр изображений MMS: листание между картинками одного
 * сообщения, масштабирование жестом, сохранение в галерею и «Поделиться».
 * Всё читается из системного провайдера, сеть не используется.
 */
@Composable
internal fun ImageAttachmentViewer(
    attachments: List<MmsAttachment>,
    initialPartId: Long,
    onDismiss: () -> Unit,
) {
    val images = remember(attachments) { attachments.filter { it.isImage } }
    if (images.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialPage =
        remember(initialPartId, images) { images.indexOfFirst { it.partId == initialPartId }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { images.size })
    val current = images[pagerState.currentPage.coerceIn(images.indices)]
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("image_viewer"),
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                ZoomableAttachmentImage(
                    attachment = images[page],
                    label = stringResource(R.string.chat_mms_image_a11y, page + 1),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = SMALL_PADDING)
                        .testTag("image_viewer_toolbar"),
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("image_viewer_close")) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.chat_image_close),
                        tint = Color.White,
                    )
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${images.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = SMALL_PADDING),
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { shareMmsAttachment(context, current) },
                    modifier = Modifier.testTag("image_viewer_share"),
                ) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = stringResource(R.string.action_share),
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            val saved = saveAttachmentToGallery(context, current)
                            val message = if (saved) R.string.chat_image_saved else R.string.chat_image_save_failed
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.testTag("image_viewer_save"),
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = stringResource(R.string.chat_image_save),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableAttachmentImage(
    attachment: MmsAttachment,
    label: String,
) {
    val context = LocalContext.current
    var scale by remember(attachment.partId) { mutableFloatStateOf(1f) }
    var offset by remember(attachment.partId) { mutableStateOf(Offset.Zero) }
    val transformState =
        rememberTransformableState { _, zoomChange, panChange, _ ->
            val nextScale = (scale * zoomChange).coerceIn(1f, MAX_ZOOM)
            scale = nextScale
            offset = if (nextScale > 1f) offset + panChange else Offset.Zero
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxSize()
                .transformable(transformState)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(mmsPartUri(attachment.partId)).build(),
            contentDescription = label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().testTag("image_viewer_image_${attachment.partId}"),
        )
    }
}

private const val MAX_ZOOM = 5f
private val SMALL_PADDING = 8.dp
private const val ALBUM_NAME = "Messages"
private const val SHARED_DIR = "shared"

/** Имя файла для галереи: исходное имя с расширением или image_<id>.<расширение по MIME>. */
internal fun galleryFileName(attachment: MmsAttachment): String {
    val name = attachment.fileName.substringAfterLast('/').trim()
    if (name.contains('.') && name.substringBeforeLast('.').isNotBlank()) return name
    val extension =
        when (
            attachment.contentType
                .lowercase()
                .substringBefore(';')
                .trim()
        ) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else ->
                if (attachment.contentType.startsWith("image/")) {
                    attachment.contentType
                        .substringAfter('/')
                        .substringBefore('+')
                        .ifBlank { "jpg" }
                } else {
                    "jpg"
                }
        }
    return "image_${attachment.partId}.$extension"
}

internal suspend fun saveAttachmentToGallery(
    context: Context,
    attachment: MmsAttachment,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, galleryFileName(attachment))
                    put(MediaStore.MediaColumns.MIME_TYPE, attachment.contentType.ifBlank { "image/jpeg" })
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM_NAME")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            val copied =
                resolver.openInputStream(Uri.parse(mmsPartUri(attachment.partId)))?.use { input ->
                    resolver.openOutputStream(uri)?.use { output ->
                        input.copyTo(output)
                        true
                    } ?: false
                } ?: false
            if (!copied) {
                resolver.delete(uri, null, null)
                return@runCatching false
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

/** Сохраняет вложения в галерею и возвращает число успешно сохранённых. */
internal suspend fun saveMmsAttachmentsToGallery(
    context: Context,
    attachments: List<MmsAttachment>,
): Int = attachments.count { attachment -> saveAttachmentToGallery(context, attachment) }

/** Делится любой частью MMS (фото, аудио или файлом) через кэш и FileProvider. */
internal fun shareMmsAttachment(
    context: Context,
    attachment: MmsAttachment,
) {
    val shared =
        runCatching {
            val uri = cacheAttachmentForShare(context, attachment) ?: return@runCatching false
            val send =
                Intent(Intent.ACTION_SEND).apply {
                    type = attachment.contentType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            context.startActivity(Intent.createChooser(send, context.getString(R.string.action_share)))
            true
        }.getOrDefault(false)
    if (!shared) {
        Toast.makeText(context, R.string.chat_image_share_failed, Toast.LENGTH_SHORT).show()
    }
}

/** Делится несколькими вложениями одним системным выбором (ACTION_SEND_MULTIPLE). */
internal fun shareMmsAttachments(
    context: Context,
    attachments: List<MmsAttachment>,
) {
    if (attachments.isEmpty()) return
    if (attachments.size == 1) {
        shareMmsAttachment(context, attachments.first())
        return
    }
    val shared =
        runCatching {
            val uris = ArrayList(attachments.mapNotNull { attachment -> cacheAttachmentForShare(context, attachment) })
            if (uris.isEmpty()) return@runCatching false
            val type = if (attachments.all { attachment -> attachment.isImage }) "image/*" else "*/*"
            val send =
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    this.type = type
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            context.startActivity(Intent.createChooser(send, context.getString(R.string.action_share)))
            true
        }.getOrDefault(false)
    if (!shared) {
        Toast.makeText(context, R.string.chat_image_share_failed, Toast.LENGTH_SHORT).show()
    }
}

/** Копирует часть MMS в кэш и отдаёт безопасный FileProvider-URI для шаринга. */
private fun cacheAttachmentForShare(
    context: Context,
    attachment: MmsAttachment,
): Uri? =
    runCatching {
        val dir = File(context.cacheDir, SHARED_DIR).apply { mkdirs() }
        val shareName =
            if (attachment.isImage) {
                galleryFileName(attachment)
            } else {
                attachment.fileName
                    .substringAfterLast('/')
                    .trim()
                    .ifBlank { "attachment_${attachment.partId}" }
            }
        val extension =
            shareName
                .substringAfterLast('.', "bin")
                .filter(Char::isLetterOrDigit)
                .ifBlank { "bin" }
        val file = File(dir, "shared_${attachment.partId}.$extension")
        context.contentResolver.openInputStream(Uri.parse(mmsPartUri(attachment.partId)))?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return@runCatching null
        FileProvider.getUriForFile(context, "${context.packageName}.mmsfiles", file)
    }.getOrNull()
