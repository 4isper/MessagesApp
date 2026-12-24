package com.m4isper.messagesapp.presentation.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.presentation.chat.components.mmsPartUri
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Сетка фото в «Медиа и файлах» и панель множественного выбора (поделиться/сохранить). */
internal fun selectedAttachments(
    entries: List<MediaEntry>,
    selectedIds: Set<Long>,
): List<MmsAttachment> =
    entries.filter { entry -> entry.item.partId in selectedIds }.map { entry -> entry.item.attachment }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaSelectionTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
) {
    TopAppBar(
        modifier = Modifier.testTag("media_selection_top_bar"),
        navigationIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("media_selection_close"),
            ) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
            }
        },
        title = {
            Text(
                text = stringResource(R.string.selection_count, selectedCount),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        actions = {
            IconButton(
                onClick = onShare,
                modifier = Modifier.testTag("media_selection_share"),
            ) {
                Icon(imageVector = Icons.Filled.Share, contentDescription = stringResource(R.string.action_share))
            }
            IconButton(
                onClick = onSave,
                modifier = Modifier.testTag("media_selection_save"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = stringResource(R.string.media_save_selected),
                )
            }
        },
    )
}

@Composable
internal fun MediaPhotoGrid(
    entries: List<MediaEntry>,
    selectedIds: Set<Long>,
    selectionMode: Boolean,
    bottomPadding: Dp,
    onOpenImage: (Long) -> Unit,
    onToggleSelect: (Long) -> Unit,
) {
    val spacing = LocalSpacing.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GRID_MIN_SIZE),
        modifier = Modifier.fillMaxSize().testTag("media_grid"),
        contentPadding = PaddingValues(top = spacing.xs, bottom = bottomPadding),
    ) {
        items(count = entries.size, key = { index -> entries[index].item.partId }) { index ->
            val entry = entries[index]
            MediaPhotoTile(
                entry = entry,
                selected = entry.item.partId in selectedIds,
                onClick = {
                    if (selectionMode) onToggleSelect(entry.item.partId) else onOpenImage(entry.item.partId)
                },
                onLongClick = { onToggleSelect(entry.item.partId) },
            )
        }
    }
}

@Composable
private fun MediaPhotoTile(
    entry: MediaEntry,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val attachment = entry.item.attachment
    val label = attachment.fileName.ifBlank { stringResource(R.string.media_photo_title) }
    val shape = RoundedCornerShape(TILE_CORNER)
    Box(
        modifier =
            Modifier
                .aspectRatio(1f)
                .padding(spacing.xs)
                .semantics { this.selected = selected }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .testTag("media_tile_${attachment.partId}"),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(mmsPartUri(attachment.partId)).build(),
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .then(
                        if (selected) {
                            Modifier.border(SELECTED_BORDER, MaterialTheme.colorScheme.primary, shape)
                        } else {
                            Modifier
                        },
                    ),
        )
        if (selected) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_SCRIM_ALPHA)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(SELECTED_ICON_SIZE),
                )
            }
        }
    }
}

private val TILE_CORNER = 10.dp
private val GRID_MIN_SIZE = 104.dp
private val SELECTED_BORDER = 2.dp
private val SELECTED_ICON_SIZE = 32.dp
private const val SELECTED_SCRIM_ALPHA = 0.35f
