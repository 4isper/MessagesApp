package com.m4isper.messagesapp.presentation.spam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Папка «Спам»: отфильтрованные и помеченные вручную отправители; вход в правила — в топбаре. */
@Composable
fun SpamScreen(
    onOpenChat: (threadId: Long, address: String, title: String, contactId: Long?, isGroup: Boolean) -> Unit,
    onRulesClick: () -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: SpamViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("spam_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.spam_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "spam_back",
                actions = {
                    IconButton(
                        onClick = onRulesClick,
                        modifier = Modifier.testTag("spam_rules"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.spam_rules_a11y),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            if (uiState.conversations.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Block,
                    title = stringResource(R.string.spam_empty_title),
                    description = stringResource(R.string.spam_empty_subtitle),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = spacing.s),
                ) {
                    items(items = uiState.conversations, key = { it.threadId }) { conversation ->
                        SpamCard(
                            conversation = conversation,
                            onOpen = {
                                onOpenChat(
                                    conversation.threadId,
                                    conversation.primary?.address.orEmpty(),
                                    conversation.title,
                                    conversation.primary?.contactId,
                                    conversation.isGroup,
                                )
                            },
                            onNotSpam = { viewModel.notSpam(conversation.primary?.address.orEmpty()) },
                            onBlock = { viewModel.block(conversation) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpamCard(
    conversation: ConversationSummary,
    onOpen: () -> Unit,
    onNotSpam: () -> Unit,
    onBlock: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("spam_item"),
    ) {
        Column(modifier = Modifier.padding(start = spacing.m, end = spacing.s, top = spacing.s)) {
            Text(
                text = conversation.title.ifBlank { conversation.primary?.address.orEmpty() },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle =
                conversation.primary
                    ?.address
                    .orEmpty()
                    .displayLabel()
            if (subtitle.isNotBlank() && subtitle != conversation.title) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = conversation.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = spacing.xs),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onNotSpam,
                    modifier = Modifier.testTag("spam_not_spam"),
                ) {
                    Text(stringResource(R.string.spam_not_spam))
                }
                TextButton(
                    onClick = onBlock,
                    modifier = Modifier.testTag("spam_block"),
                ) {
                    Text(
                        text = stringResource(R.string.spam_block),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
