package com.m4isper.messagesapp.presentation.chat.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Вложения, подготовленные к отправке: превью картинок и чипы файлов с удалением. */
@Composable
internal fun DraftAttachmentStrip(
    attachments: List<MmsAttachmentDraft>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.m, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        attachments.forEachIndexed { index, attachment ->
            DraftAttachmentChip(attachment = attachment, index = index, onRemove = { onRemove(index) })
        }
    }
}

@Composable
private fun DraftAttachmentChip(
    attachment: MmsAttachmentDraft,
    index: Int,
    onRemove: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Surface(
        shape = RoundedCornerShape(CHIP_CORNER),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.testTag("draft_attachment_$index"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val thumbnail =
                if (attachment.isImage) {
                    remember(attachment.data) { thumbnailOf(attachment.data) }
                } else {
                    null
                }
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(CHIP_THUMB).clip(RoundedCornerShape(CHIP_CORNER)),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = spacing.s).size(CHIP_ICON),
                )
            }
            Text(
                text = attachment.fileName.ifBlank { attachment.contentType },
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = spacing.xs).widthIn(max = CHIP_NAME_MAX_WIDTH),
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(CHIP_REMOVE_SIZE).testTag("draft_attachment_remove_$index"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.chat_attach_remove),
                    modifier = Modifier.size(CHIP_REMOVE_ICON),
                )
            }
        }
    }
}

/** Маленькая превьюшка для чипа: уменьшенный образец уже сжатого JPEG. */
private fun thumbnailOf(data: ByteArray): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
    val largest = maxOf(bounds.outWidth, bounds.outHeight)
    if (largest <= 0) return null
    var sample = 1
    while (largest / (sample * 2) >= THUMBNAIL_PX) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(data, 0, data.size, options)?.asImageBitmap()
}

private val CHIP_THUMB = 40.dp
private val CHIP_ICON = 18.dp
private val CHIP_NAME_MAX_WIDTH = 120.dp
private val CHIP_REMOVE_SIZE = 32.dp
private val CHIP_REMOVE_ICON = 16.dp
private val CHIP_CORNER = 12.dp
private const val THUMBNAIL_PX = 96
