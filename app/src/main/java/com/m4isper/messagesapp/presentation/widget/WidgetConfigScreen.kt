package com.m4isper.messagesapp.presentation.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.flow.first

private data class WidgetConfigUi(
    val locked: Boolean = false,
    val conversations: List<ConversationSummary> = emptyList(),
)

/** Экран выбора: последние диалоги или один закреплённый чат; при замке список скрыт. */
@Composable
internal fun WidgetConfigScreen(
    onDone: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    var state by remember { mutableStateOf<WidgetConfigUi?>(null) }
    LaunchedEffect(Unit) {
        val graph = (context.applicationContext as? MessagesApplication)?.appGraph
        state =
            runCatching {
                val locked = graph?.observeSecurity()?.first()?.appLockEnabled ?: false
                val active =
                    if (locked) {
                        emptyList()
                    } else {
                        graph
                            ?.observeConversationList
                            ?.loadFresh()
                            ?.active
                            .orEmpty()
                    }
                WidgetConfigUi(locked = locked, conversations = active)
            }.getOrElse { WidgetConfigUi() }
    }
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.widget_config_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = spacing.l, end = spacing.l, top = spacing.l),
            )
            Text(
                text = stringResource(R.string.widget_config_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = spacing.l, vertical = spacing.xs),
            )
            val ui = state
            if (ui == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("widget_config_list"),
                    contentPadding = PaddingValues(vertical = spacing.s),
                ) {
                    if (ui.locked) {
                        item(key = "locked") {
                            Text(
                                text = stringResource(R.string.widget_config_locked),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = spacing.l, vertical = spacing.s),
                            )
                        }
                    }
                    item(key = "all") {
                        ConfigOption(
                            title = stringResource(R.string.widget_config_all),
                            subtitle = stringResource(R.string.widget_config_all_subtitle),
                            testTag = "widget_config_all",
                            onClick = { onDone(null) },
                        )
                    }
                    items(items = ui.conversations, key = { it.threadId }) { conversation ->
                        val address = conversation.primary?.address.orEmpty()
                        ConfigOption(
                            title = conversation.title.ifBlank { address },
                            subtitle =
                                if (address.isNotBlank() &&
                                    address != conversation.title
                                ) {
                                    address
                                } else {
                                    conversation.snippet
                                },
                            testTag = "widget_config_item_${conversation.threadId}",
                            onClick = { onDone(conversation.threadId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigOption(
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(spacing.m)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
