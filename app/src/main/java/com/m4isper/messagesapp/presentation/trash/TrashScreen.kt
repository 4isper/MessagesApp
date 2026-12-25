package com.m4isper.messagesapp.presentation.trash

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.TrashEntry
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ConfirmDialog
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Корзина удалённых чатов: восстановление в провайдер или удаление навсегда. */
@Composable
fun TrashScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: TrashViewModel = metroViewModel(),
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timePattern = rememberTimePattern()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<TrashEntry?>(null) }
    var pendingClear by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val unknownTitle = stringResource(R.string.conversation_unknown)

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("trash_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.trash_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "trash_back",
                actions = {
                    if (entries.isNotEmpty()) {
                        IconButton(
                            onClick = { pendingClear = true },
                            modifier = Modifier.testTag("trash_clear_all"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = stringResource(R.string.trash_clear_all),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(top = innerPadding.calculateTopPadding())) {
            if (entries.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = spacing.m)) {
                    Text(
                        text = stringResource(R.string.trash_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = spacing.m).testTag("trash_summary"),
                    )
                    EmptyState(
                        icon = Icons.Filled.DeleteSweep,
                        title = stringResource(R.string.trash_empty_title),
                        description = stringResource(R.string.trash_empty_description),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("trash_list"),
                    contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + spacing.xl),
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.trash_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier =
                                Modifier
                                    .padding(horizontal = spacing.m, vertical = spacing.s)
                                    .testTag("trash_summary"),
                        )
                    }
                    items(items = entries, key = { entry -> entry.id }) { entry ->
                        TrashItemCard(
                            entry = entry,
                            deletedLabel =
                                stringResource(
                                    R.string.trash_deleted_at,
                                    formatMessageDateTime(entry.deletedAtMillis, zone, locale, timePattern),
                                ),
                            title = entry.title.ifBlank { unknownTitle }.displayLabel(),
                            enabled = !busy,
                            onRestore = {
                                busy = true
                                scope.launch {
                                    val ok = runCatching { viewModel.restore(entry.id) }.getOrDefault(false)
                                    busy = false
                                    val message = if (ok) R.string.trash_restored else R.string.trash_restore_failed
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = { pendingDelete = entry },
                        )
                    }
                }
            }
        }
    }

    if (pendingClear) {
        ConfirmDialog(
            title = stringResource(R.string.trash_clear_confirm_title),
            text = stringResource(R.string.trash_clear_confirm_text),
            confirmLabel = stringResource(R.string.trash_clear_confirm),
            onConfirm = {
                pendingClear = false
                scope.launch {
                    ignoreFailure { viewModel.clearAll() }
                    Toast.makeText(context, R.string.trash_cleared, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { pendingClear = false },
            danger = true,
            confirmTestTag = "trash_clear_confirm",
            dismissTestTag = "trash_clear_cancel",
        )
    }

    pendingDelete?.let { entry ->
        ConfirmDialog(
            title = stringResource(R.string.trash_delete_confirm_title),
            text =
                stringResource(
                    R.string.trash_delete_confirm_text,
                    entry.title.ifBlank { unknownTitle }.displayLabel(),
                ),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                pendingDelete = null
                scope.launch {
                    ignoreFailure { viewModel.remove(entry.id) }
                    Toast.makeText(context, R.string.trash_removed, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { pendingDelete = null },
            danger = true,
            confirmTestTag = "trash_delete_confirm",
            dismissTestTag = "trash_delete_cancel",
        )
    }
}

@Composable
private fun TrashItemCard(
    entry: TrashEntry,
    title: String,
    deletedLabel: String,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("trash_item_${entry.id}"),
    ) {
        Column(modifier = Modifier.padding(start = spacing.m, end = spacing.s, top = spacing.m, bottom = spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(spacing.s))
                Text(
                    text = deletedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry.preview.isNotBlank()) {
                Spacer(modifier = Modifier.padding(top = spacing.xs))
                Text(
                    text = entry.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.padding(top = spacing.xs))
            Text(
                text = stringResource(R.string.trash_messages_count, entry.messageCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onRestore,
                    enabled = enabled,
                    modifier = Modifier.testTag("trash_restore_${entry.id}"),
                ) {
                    Text(stringResource(R.string.trash_restore))
                }
                TextButton(
                    onClick = onDelete,
                    enabled = enabled,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("trash_delete_${entry.id}"),
                ) {
                    Text(stringResource(R.string.trash_delete_forever))
                }
            }
        }
    }
}
