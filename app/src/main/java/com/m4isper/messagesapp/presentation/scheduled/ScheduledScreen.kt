package com.m4isper.messagesapp.presentation.scheduled

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.chat.components.simDisplayLabel
import com.m4isper.messagesapp.presentation.chat.repeatLabelText
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel
import java.time.ZoneId

/** Очередь отложенных SMS: время, адресат, текст и отмена; внизу — подсказка про батарею. */
@Composable
fun ScheduledScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ScheduledViewModel = metroViewModel(),
) {
    val items by viewModel.uiState.collectAsStateWithLifecycle()
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    var editingId by remember { mutableStateOf<String?>(null) }
    val editing = items.firstOrNull { item -> item.id == editingId }
    var attachmentFailed by remember { mutableStateOf(false) }
    val attachmentFailedText = stringResource(R.string.scheduled_attachment_failed)
    LaunchedEffect(attachmentFailed) {
        if (!attachmentFailed) return@LaunchedEffect
        Toast.makeText(context, attachmentFailedText, Toast.LENGTH_SHORT).show()
        attachmentFailed = false
    }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("scheduled_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_scheduled_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "scheduled_back",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            if (items.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Outlined.Schedule,
                            title = stringResource(R.string.scheduled_empty_title),
                            description = stringResource(R.string.scheduled_empty_subtitle),
                        )
                    }
                    BatteryHintCard(modifier = Modifier.padding(spacing.m))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = spacing.s),
                ) {
                    items(items = items, key = { item -> item.id }) { item ->
                        ScheduledCard(
                            item = item,
                            sims = sims,
                            onEdit = { editingId = item.id },
                            onCancel = { viewModel.cancel(item.id) },
                        )
                    }
                    item {
                        BatteryHintCard(modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s))
                    }
                }
            }
        }
    }
    ScheduledEditHost(
        item = editing,
        sims = sims,
        onDismiss = { editingId = null },
        onSave = { updated ->
            editingId = null
            viewModel.update(updated)
        },
        onAddAttachment = { message, uri ->
            viewModel.addAttachment(message.id, uri) { ok -> if (!ok) attachmentFailed = true }
        },
        onRemoveAttachment = { message, filePath -> viewModel.removeAttachment(message.id, filePath) },
    )
}

@Composable
private fun ScheduledCard(
    item: ScheduledMessage,
    sims: List<SimInfo>,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val time = formatMessageDateTime(item.sendAtMillis, zone, locale, timePattern)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("scheduled_item"),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.m, top = spacing.s, bottom = spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (item.repeat != RepeatRule.NONE) {
                    Text(
                        text =
                            stringResource(
                                R.string.scheduled_repeat_label,
                                repeatLabelText(item.repeat, item.repeatDays, locale),
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val simLabel = scheduledSimLabel(item.subscriptionId, sims)
                if (simLabel != null) {
                    Text(
                        text = stringResource(R.string.scheduled_sim_via, simLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("scheduled_item_sim"),
                    )
                }
                if (item.subject.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.scheduled_mms_subject, item.subject),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.attachments.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.scheduled_mms_attachments, item.attachments.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = item.address,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.body.isNotBlank()) {
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(spacing.xs))
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("scheduled_item_edit"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.scheduled_edit_action),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("scheduled_item_cancel"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.scheduled_cancel),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** Подпись выбранной SIM для карточки; для SIM по умолчанию или неизвестной карты — null. */
@Composable
private fun scheduledSimLabel(
    subscriptionId: Int?,
    sims: List<SimInfo>,
): String? {
    if (subscriptionId == null) return null
    val index = sims.indexOfFirst { it.subscriptionId == subscriptionId }
    return if (index >= 0) simDisplayLabel(sims[index], index) else null
}

@Composable
private fun BatteryHintCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier.fillMaxWidth().testTag("scheduled_battery_hint"),
    ) {
        Column(modifier = Modifier.padding(spacing.m)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(modifier = Modifier.width(spacing.s))
                Text(
                    text = stringResource(R.string.scheduled_battery_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            TextButton(
                onClick = {
                    val intent =
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                    ignoreFailure { context.startActivity(intent) }
                },
                modifier = Modifier.testTag("scheduled_battery_settings"),
            ) {
                Text(stringResource(R.string.scheduled_battery_settings))
            }
        }
    }
}
