package com.m4isper.messagesapp.presentation.chat.components

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.domain.model.MmsSlide
import com.m4isper.messagesapp.presentation.common.contacts.openMmsVCard
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.launch

/**
 * Уже сохранённые в провайдере вложения MMS: картинки показываются превью
 * (читаются с устройства, без сети), аудио играет на месте, vCard открывается
 * в «Контактах», остальные — строкой с именем или типом.
 */
@Composable
internal fun MmsAttachmentStrip(
    attachments: List<MmsAttachment>,
    contentColor: Color,
    modifier: Modifier = Modifier,
    slides: List<MmsSlide> = emptyList(),
) {
    val spacing = LocalSpacing.current
    var viewerPartId by remember { mutableStateOf<Long?>(null) }
    var showSlides by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (slides.isNotEmpty()) {
                TextButton(
                    onClick = { showSlides = true },
                    modifier = Modifier.testTag("mms_slides_open"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Slideshow,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.width(ICON_SIZE).height(ICON_SIZE),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.mms_slides_open, slides.size),
                        color = contentColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            attachments.forEachIndexed { index, attachment ->
                when {
                    attachment.isImage ->
                        MmsImageAttachment(
                            attachment = attachment,
                            index = index,
                            onClick = { viewerPartId = attachment.partId },
                        )
                    attachment.isAudio -> AudioAttachmentPlayer(attachment = attachment, contentColor = contentColor)
                    attachment.isVCard -> MmsVCardAttachment(attachment = attachment, contentColor = contentColor)
                    else -> MmsFileAttachment(attachment = attachment, contentColor = contentColor)
                }
            }
        }
    }
    viewerPartId?.let { partId ->
        ImageAttachmentViewer(
            attachments = attachments,
            initialPartId = partId,
            onDismiss = { viewerPartId = null },
        )
    }
    if (showSlides && slides.isNotEmpty()) {
        MmsSlideshowDialog(slides = slides, onDismiss = { showSlides = false })
    }
}

@Composable
private fun MmsImageAttachment(
    attachment: MmsAttachment,
    index: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val label = stringResource(R.string.chat_mms_image_a11y, index + 1)
    AsyncImage(
        model =
            ImageRequest
                .Builder(context)
                .data(mmsPartUri(attachment.partId))
                .crossfade(true)
                .build(),
        contentDescription = label,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier
                .width(IMAGE_WIDTH)
                .height(IMAGE_HEIGHT)
                .clip(RoundedCornerShape(IMAGE_CORNER))
                .clickable(onClick = onClick)
                .testTag("mms_image_${attachment.partId}"),
    )
}

@Composable
private fun MmsFileAttachment(
    attachment: MmsAttachment,
    contentColor: Color,
) {
    val spacing = LocalSpacing.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.AttachFile,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.width(ICON_SIZE).height(ICON_SIZE),
        )
        Spacer(modifier = Modifier.width(spacing.xs))
        Text(
            text = attachment.fileName.ifBlank { attachment.contentType },
            style = MaterialTheme.typography.bodySmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("mms_attachment_${attachment.partId}"),
        )
    }
}

/** Карточка контакта из MMS: по тапу — предпросмотр импорта в «Контактах». */
@Composable
private fun MmsVCardAttachment(
    attachment: MmsAttachment,
    contentColor: Color,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spacing = LocalSpacing.current
    val contactLabel = stringResource(R.string.mms_vcard_label)
    val failedMessage = stringResource(R.string.mms_vcard_open_failed)
    val label = if (attachment.fileName.isBlank()) contactLabel else "$contactLabel · ${attachment.fileName}"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .clip(RoundedCornerShape(VCARD_CORNER))
                .testTag("mms_vcard_${attachment.partId}")
                .clickable {
                    scope.launch {
                        if (!openMmsVCard(context, attachment)) {
                            Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
                        }
                    }
                }.padding(vertical = VCARD_PADDING),
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.width(ICON_SIZE).height(ICON_SIZE),
        )
        Spacer(modifier = Modifier.width(spacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Часть MMS лежит в системном провайдере по этому адресу; Coil и плеер читают её через ContentResolver. */
internal fun mmsPartUri(partId: Long): String = "content://mms/part/$partId"

private val IMAGE_WIDTH = 220.dp
private val IMAGE_HEIGHT = 160.dp
private val IMAGE_CORNER = 12.dp
private val VCARD_CORNER = 8.dp
private val VCARD_PADDING = 4.dp
private val ICON_SIZE = 16.dp
