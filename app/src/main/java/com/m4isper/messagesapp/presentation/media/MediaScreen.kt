package com.m4isper.messagesapp.presentation.media

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.presentation.chat.components.AudioAttachmentPlayer
import com.m4isper.messagesapp.presentation.chat.components.ImageAttachmentViewer
import com.m4isper.messagesapp.presentation.chat.components.mmsPartUri
import com.m4isper.messagesapp.presentation.chat.components.saveMmsAttachmentsToGallery
import com.m4isper.messagesapp.presentation.chat.components.shareMmsAttachment
import com.m4isper.messagesapp.presentation.chat.components.shareMmsAttachments
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ListSkeleton
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Общая витрина вложений MMS из всех чатов: фильтр по типу, просмотр фото,
 * проигрывание аудио и отправка файлов через системный выбор приложений.
 * Всё читается из провайдера устройства, сеть не используется.
 */
@Composable
fun MediaScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: MediaViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timePattern = rememberTimePattern()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var viewerPartId by remember { mutableStateOf<Long?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    LaunchedEffect(uiState.filter, uiState.period, uiState.query) { selectedIds = emptySet() }
    val saveFailedText = stringResource(R.string.media_save_failed)
    val savedTextTemplate = stringResource(R.string.media_saved_count)
    val visible =
        remember(uiState.items, uiState.filter, uiState.period, uiState.query) {
            filterMedia(
                items = uiState.items,
                filter = uiState.filter,
                period = uiState.period,
                nowMillis = System.currentTimeMillis(),
                query = uiState.query,
            )
        }
    val images =
        remember(uiState.items) {
            uiState.items.map { entry -> entry.item.attachment }.filter { attachment -> attachment.isImage }
        }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("media_screen"),
        topBar = {
            if (selectedIds.isNotEmpty()) {
                MediaSelectionTopBar(
                    selectedCount = selectedIds.size,
                    onClose = { selectedIds = emptySet() },
                    onShare = {
                        shareMmsAttachments(context, selectedAttachments(visible, selectedIds))
                        selectedIds = emptySet()
                    },
                    onSave = {
                        val chosen = selectedAttachments(visible, selectedIds)
                        selectedIds = emptySet()
                        scope.launch {
                            val saved = saveMmsAttachmentsToGallery(context, chosen)
                            val message = if (saved > 0) savedTextTemplate.format(saved) else saveFailedText
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            } else {
                ScreenTopBar(
                    title = stringResource(R.string.media_title),
                    showBackButton = showBackButton,
                    onBack = onBack,
                    backTestTag = "media_back",
                )
            }
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(top = innerPadding.calculateTopPadding())) {
            Column(modifier = Modifier.fillMaxSize()) {
                MediaSearchField(
                    query = uiState.query,
                    onQueryChange = viewModel::setQuery,
                )
                MediaFilterRow(
                    selected = uiState.filter,
                    onSelect = viewModel::setFilter,
                )
                MediaPeriodRow(
                    selected = uiState.period,
                    onSelect = viewModel::setPeriod,
                )
                when {
                    uiState.loading -> ListSkeleton()
                    uiState.items.isEmpty() -> MediaEmptyState()
                    visible.isEmpty() ->
                        EmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = stringResource(R.string.media_filter_empty),
                            primaryLabel = stringResource(R.string.conversations_filter_reset),
                            onPrimaryClick = {
                                viewModel.setFilter(MediaFilter.ALL)
                                viewModel.setPeriod(MediaPeriod.ALL)
                                viewModel.setQuery("")
                            },
                        )
                    uiState.filter == MediaFilter.IMAGES ->
                        MediaPhotoGrid(
                            entries = visible,
                            selectedIds = selectedIds,
                            selectionMode = selectedIds.isNotEmpty(),
                            bottomPadding = innerPadding.calculateBottomPadding() + spacing.xl,
                            onOpenImage = { partId -> viewerPartId = partId },
                            onToggleSelect = { partId ->
                                selectedIds =
                                    if (partId in selectedIds) selectedIds - partId else selectedIds + partId
                            },
                        )
                    else ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag("media_list"),
                            contentPadding =
                                PaddingValues(
                                    top = spacing.xs,
                                    bottom = innerPadding.calculateBottomPadding() + spacing.xl,
                                ),
                        ) {
                            items(items = visible, key = { entry -> entry.item.partId }) { entry ->
                                MediaItemCard(
                                    entry = entry,
                                    zone = zone,
                                    locale = locale,
                                    timePattern = timePattern,
                                    onOpenImage = { partId -> viewerPartId = partId },
                                    onShare = { attachment -> shareMmsAttachment(context, attachment) },
                                )
                            }
                        }
                }
            }
        }
    }

    viewerPartId?.let { partId ->
        ImageAttachmentViewer(
            attachments = images,
            initialPartId = partId,
            onDismiss = { viewerPartId = null },
        )
    }
}

@Composable
private fun MediaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.media_search_hint)) },
        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("media_search"),
    )
}

@Composable
private fun MediaFilterRow(
    selected: MediaFilter,
    onSelect: (MediaFilter) -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.m, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        MediaFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(filter.labelRes)) },
                modifier = Modifier.testTag("media_filter_${filter.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun MediaPeriodRow(
    selected: MediaPeriod,
    onSelect: (MediaPeriod) -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.m, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        MediaPeriod.entries.forEach { period ->
            FilterChip(
                selected = period == selected,
                onClick = { onSelect(period) },
                label = { Text(stringResource(period.labelRes)) },
                modifier = Modifier.testTag("media_period_${period.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun MediaItemCard(
    entry: MediaEntry,
    zone: ZoneId,
    locale: java.util.Locale,
    timePattern: String,
    onOpenImage: (Long) -> Unit,
    onShare: (MmsAttachment) -> Unit,
) {
    val spacing = LocalSpacing.current
    val attachment = entry.item.attachment
    val chatTitle = entry.chatTitle.ifBlank { stringResource(R.string.conversation_unknown) }.displayLabel()
    val dateText =
        remember(entry.item.dateMillis, zone, locale, timePattern) {
            formatMessageDateTime(entry.item.dateMillis, zone, locale, timePattern)
        }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("media_item_${entry.item.partId}"),
    ) {
        when {
            attachment.isImage ->
                MediaImageRow(
                    attachment = attachment,
                    chatTitle = chatTitle,
                    dateText = dateText,
                    onClick = { onOpenImage(attachment.partId) },
                )
            attachment.isAudio ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.m, vertical = spacing.s),
                ) {
                    MediaSubtitle(text = "$chatTitle · $dateText")
                    AudioAttachmentPlayer(
                        attachment = attachment,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            else ->
                MediaFileRow(
                    attachment = attachment,
                    chatTitle = chatTitle,
                    dateText = dateText,
                    onShare = { onShare(attachment) },
                )
        }
    }
}

@Composable
private fun MediaImageRow(
    attachment: MmsAttachment,
    chatTitle: String,
    dateText: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val label = attachment.fileName.ifBlank { stringResource(R.string.media_photo_title) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(spacing.m),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(mmsPartUri(attachment.partId)).build(),
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(THUMB_SIZE)
                    .clip(RoundedCornerShape(THUMB_CORNER))
                    .testTag("media_thumb_${attachment.partId}"),
        )
        Spacer(modifier = Modifier.width(spacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MediaSubtitle(text = "$chatTitle · $dateText")
        }
    }
}

@Composable
private fun MediaFileRow(
    attachment: MmsAttachment,
    chatTitle: String,
    dateText: String,
    onShare: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = spacing.m, top = spacing.s, bottom = spacing.s),
    ) {
        Icon(
            imageVector = Icons.Filled.AttachFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(spacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = attachment.fileName.ifBlank { attachment.contentType },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MediaSubtitle(text = "$chatTitle · $dateText · ${attachment.contentType}")
        }
        IconButton(
            onClick = onShare,
            modifier = Modifier.testTag("media_share_${attachment.partId}"),
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(R.string.action_share),
            )
        }
    }
}

@Composable
private fun MediaSubtitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun MediaEmptyState() {
    EmptyState(
        icon = Icons.Filled.Image,
        title = stringResource(R.string.media_empty_title),
        description = stringResource(R.string.media_empty_description),
    )
}

private val MediaFilter.labelRes: Int
    get() =
        when (this) {
            MediaFilter.ALL -> R.string.conversations_filter_all
            MediaFilter.IMAGES -> R.string.media_filter_photos
            MediaFilter.AUDIO -> R.string.media_filter_audio
            MediaFilter.FILES -> R.string.media_filter_files
        }

private val MediaPeriod.labelRes: Int
    get() =
        when (this) {
            MediaPeriod.ALL -> R.string.media_period_all
            MediaPeriod.DAY -> R.string.media_period_day
            MediaPeriod.WEEK -> R.string.media_period_week
            MediaPeriod.MONTH -> R.string.media_period_month
            MediaPeriod.YEAR -> R.string.media_period_year
        }

private val THUMB_SIZE = 56.dp
private val THUMB_CORNER = 10.dp
