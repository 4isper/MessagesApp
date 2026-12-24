package com.m4isper.messagesapp.presentation.scheduled

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.presentation.chat.DateTimePickerDialog
import com.m4isper.messagesapp.presentation.chat.components.simDisplayLabel
import com.m4isper.messagesapp.presentation.chat.labelRes
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import java.time.ZoneId

/** Диалог правки отложенного SMS/MMS: текст, тема, вложения, время, повтор и SIM. */
@Composable
internal fun ScheduledEditHost(
    item: ScheduledMessage?,
    sims: List<SimInfo>,
    onDismiss: () -> Unit,
    onSave: (ScheduledMessage) -> Unit,
    onAddAttachment: (ScheduledMessage, String) -> Unit = { _, _ -> },
    onRemoveAttachment: (ScheduledMessage, String) -> Unit = { _, _ -> },
) {
    if (item == null) return
    var edited by remember(item.id) { mutableStateOf(item) }
    // Вложения меняются асинхронно (после выбора файла или удаления): подтягиваем их,
    // не затирая несохранённые правки текста, времени и темы.
    LaunchedEffect(item.attachments) {
        edited = edited.copy(attachments = item.attachments)
    }
    var pickingTime by remember(item.id) { mutableStateOf(false) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onAddAttachment(edited, uri.toString())
        }
    if (pickingTime) {
        DateTimePickerDialog(
            onPicked = { millis ->
                edited = edited.copy(sendAtMillis = millis)
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
        return
    }
    val spacing = com.m4isper.messagesapp.ui.theme.LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val time = formatMessageDateTime(edited.sendAtMillis, zone, locale, timePattern)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scheduled_edit_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = edited.body,
                    onValueChange = { value -> edited = edited.copy(body = value) },
                    label = { Text(stringResource(R.string.scheduled_edit_body_label)) },
                    modifier = Modifier.fillMaxWidth().testTag("scheduled_edit_body"),
                )
                OutlinedTextField(
                    value = edited.subject,
                    onValueChange = { value -> edited = edited.copy(subject = value) },
                    label = { Text(stringResource(R.string.chat_mms_subject)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("scheduled_edit_subject"),
                )
                TextButton(
                    onClick = { pickingTime = true },
                    modifier = Modifier.testTag("scheduled_edit_time"),
                ) {
                    Text(stringResource(R.string.scheduled_edit_time, time))
                }
                Text(
                    text = stringResource(R.string.schedule_repeat_title),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    RepeatRule.entries.forEach { rule ->
                        FilterChip(
                            selected = edited.repeat == rule,
                            onClick = { edited = edited.copy(repeat = rule) },
                            label = { Text(stringResource(rule.labelRes())) },
                            modifier =
                                Modifier
                                    .padding(end = spacing.xs)
                                    .testTag("scheduled_edit_repeat_${rule.name.lowercase()}"),
                        )
                    }
                }
                ScheduledAttachmentsEditor(
                    item = edited,
                    onAdd = { picker.launch(arrayOf("*/*")) },
                    onRemove = { filePath -> onRemoveAttachment(edited, filePath) },
                )
                if (sims.size > 1) {
                    ScheduledSimPicker(
                        sims = sims,
                        selectedSimId = edited.subscriptionId,
                        onSelect = { simId -> edited = edited.copy(subscriptionId = simId) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(edited) },
                enabled = edited.body.isNotBlank() || edited.isMms,
                modifier = Modifier.testTag("scheduled_edit_save"),
            ) {
                Text(stringResource(R.string.scheduled_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun ScheduledAttachmentsEditor(
    item: ScheduledMessage,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    if (item.attachments.isNotEmpty()) {
        Text(
            text = stringResource(R.string.scheduled_mms_attachments, item.attachments.size),
            style = MaterialTheme.typography.labelLarge,
        )
        item.attachments.forEach { attachment ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = attachment.fileName.ifBlank { attachment.contentType },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).testTag("scheduled_edit_attachment"),
                )
                IconButton(
                    onClick = { onRemove(attachment.filePath) },
                    modifier = Modifier.testTag("scheduled_edit_remove_attachment"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.scheduled_edit_remove_attachment),
                    )
                }
            }
        }
    }
    TextButton(
        onClick = onAdd,
        modifier = Modifier.testTag("scheduled_edit_add_attachment"),
    ) {
        Text(stringResource(R.string.scheduled_edit_add_attachment))
    }
}

/** Выбор SIM для отложенного SMS: «по умолчанию» или конкретная карта из списка. */
@Composable
private fun ScheduledSimPicker(
    sims: List<SimInfo>,
    selectedSimId: Int?,
    onSelect: (Int?) -> Unit,
) {
    val spacing = com.m4isper.messagesapp.ui.theme.LocalSpacing.current
    Text(
        text = stringResource(R.string.scheduled_edit_sim_title),
        style = MaterialTheme.typography.labelLarge,
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        FilterChip(
            selected = selectedSimId == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.chat_sim_default)) },
            modifier =
                Modifier
                    .padding(end = spacing.xs)
                    .testTag("scheduled_edit_sim_default"),
        )
        sims.forEachIndexed { index, sim ->
            FilterChip(
                selected = selectedSimId == sim.subscriptionId,
                onClick = { onSelect(sim.subscriptionId) },
                label = { Text(simDisplayLabel(sim, index)) },
                modifier =
                    Modifier
                        .padding(end = spacing.xs)
                        .testTag("scheduled_edit_sim_${sim.subscriptionId}"),
            )
        }
    }
}
