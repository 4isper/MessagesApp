package com.m4isper.messagesapp.presentation.storage

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.StorageUsage
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsSection
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch

/** Экран «Хранилище»: занятое место, разбивка по чатам и очистка вложений или всех сообщений. */
@Composable
fun StorageScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: StorageViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmAttachments by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("storage_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.storage_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "storage_back",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("storage_list"),
                contentPadding = PaddingValues(vertical = spacing.s),
            ) {
                item { StorageSummaryCard(usage = uiState.usage) }
                item {
                    SettingsSection(title = stringResource(R.string.storage_actions_title)) {
                        SettingsActionRow(
                            icon = Icons.Filled.DeleteSweep,
                            title = stringResource(R.string.storage_delete_attachments_title),
                            subtitle = stringResource(R.string.storage_delete_attachments_summary),
                            onClick = { confirmAttachments = true },
                            testTag = "storage_delete_attachments",
                        )
                        SettingsActionRow(
                            icon = Icons.Filled.DeleteForever,
                            title = stringResource(R.string.storage_delete_all_title),
                            subtitle = stringResource(R.string.storage_delete_all_summary),
                            onClick = { confirmAll = true },
                            testTag = "storage_delete_all",
                        )
                    }
                }
                item {
                    SettingsSection(title = stringResource(R.string.storage_chats_title)) {
                        if (uiState.chats.isEmpty()) {
                            SettingsInfo(label = stringResource(R.string.storage_empty), testTag = "storage_empty")
                        } else {
                            Column(modifier = Modifier.testTag("storage_chats")) {
                                uiState.chats.forEach { chat -> StorageChatItem(chat) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmAttachments) {
        ConfirmDialog(
            title = stringResource(R.string.storage_delete_attachments_confirm_title),
            text = stringResource(R.string.storage_delete_attachments_confirm_text),
            confirmLabel = stringResource(R.string.storage_delete_action),
            onConfirm = {
                confirmAttachments = false
                scope.launch {
                    val ok = viewModel.deleteAttachments()
                    val message = if (ok) R.string.storage_done else R.string.storage_delete_failed
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { confirmAttachments = false },
            confirmTestTag = "storage_delete_attachments_confirm",
            dismissTestTag = "storage_delete_attachments_cancel",
        )
    }
    if (confirmAll) {
        ConfirmDialog(
            title = stringResource(R.string.storage_delete_all_confirm_title),
            text = stringResource(R.string.storage_delete_all_confirm_text),
            confirmLabel = stringResource(R.string.storage_delete_action),
            onConfirm = {
                confirmAll = false
                scope.launch {
                    val ok = viewModel.deleteAll()
                    val message = if (ok) R.string.storage_done else R.string.storage_delete_failed
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { confirmAll = false },
            confirmTestTag = "storage_delete_all_confirm",
            dismissTestTag = "storage_delete_all_cancel",
        )
    }
}

@Composable
private fun StorageSummaryCard(usage: StorageUsage) {
    val spacing = LocalSpacing.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("storage_summary"),
    ) {
        Column(
            modifier = Modifier.padding(spacing.m),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            SummaryLine(
                label = stringResource(R.string.storage_summary_messages),
                value =
                    stringResource(
                        R.string.storage_summary_messages_value,
                        usage.messageCount,
                        usage.smsCount,
                        usage.mmsCount,
                    ),
                valueTag = "storage_summary_messages",
            )
            SummaryLine(
                label = stringResource(R.string.storage_summary_attachments),
                value =
                    stringResource(
                        R.string.storage_summary_attachments_value,
                        usage.attachmentCount,
                        formatStorageSize(usage.attachmentBytes),
                    ),
                valueTag = "storage_summary_attachments",
            )
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueTag: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(valueTag),
        )
    }
}

@Composable
private fun StorageChatItem(chat: StorageChatRow) {
    val spacing = LocalSpacing.current
    val title = chat.title.ifBlank { stringResource(R.string.storage_chat_fallback, chat.threadId) }
    val subtitle =
        if (chat.attachmentBytes > 0L) {
            stringResource(
                R.string.storage_chat_messages_attachments,
                chat.messageCount,
                formatStorageSize(chat.attachmentBytes),
            )
        } else {
            stringResource(R.string.storage_chat_messages, chat.messageCount)
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.s)
                .testTag("storage_chat_${chat.threadId}"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
