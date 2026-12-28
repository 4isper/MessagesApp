package com.m4isper.messagesapp.presentation.starred

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.SearchMessageHit
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ErrorState
import com.m4isper.messagesapp.ui.components.ListSkeleton
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import java.time.ZoneId

/** Избранные сообщения: звёздочка из чата, переход к сообщению и снятие отметки. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredScreen(
    onOpenChat: (SearchMessageHit) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: StarredViewModel = metroViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("starred_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.starred_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "starred_back_button",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(top = innerPadding.calculateTopPadding())) {
            when (val content = uiState.content) {
                Loadable.Loading -> ListSkeleton()
                is Loadable.Error ->
                    ErrorState(
                        icon = Icons.Filled.Star,
                        title = stringResource(R.string.starred_load_error),
                    )
                Loadable.Empty ->
                    EmptyState(
                        icon = Icons.Filled.Star,
                        title = stringResource(R.string.starred_empty_title),
                        description = stringResource(R.string.starred_empty_subtitle),
                    )
                is Loadable.Content ->
                    StarredList(
                        hits = content.data,
                        onOpen = onOpenChat,
                        onUnstar = viewModel::unstar,
                    )
            }
        }
    }
}

@Composable
private fun StarredList(
    hits: List<SearchMessageHit>,
    onOpen: (SearchMessageHit) -> Unit,
    onUnstar: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("starred_list"),
        contentPadding = PaddingValues(vertical = spacing.xs),
    ) {
        items(items = hits, key = { hit -> hit.messageKey }) { hit ->
            StarredRow(hit = hit, onOpen = { onOpen(hit) }, onUnstar = { onUnstar(hit.messageKey) })
        }
    }
}

@Composable
private fun StarredRow(
    hit: SearchMessageHit,
    onOpen: () -> Unit,
    onUnstar: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val title = hit.senderLabel.ifBlank { hit.address }.displayLabel()
    val timeText = formatMessageDateTime(hit.timestampMillis, zone, locale, timePattern)
    val body =
        hit.body.ifBlank {
            if (hit.isMms) stringResource(R.string.chat_mms_placeholder) else ""
        }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onOpen)
                .testTag("starred_row_${hit.messageKey}"),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.m, end = spacing.xs, top = spacing.s, bottom = spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title.ifBlank { stringResource(R.string.conversation_unknown) },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(spacing.s))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onUnstar,
                modifier = Modifier.testTag("starred_unstar_${hit.messageKey}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = stringResource(R.string.chat_message_menu_unstar),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
