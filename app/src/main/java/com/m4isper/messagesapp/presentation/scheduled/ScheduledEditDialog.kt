package com.m4isper.messagesapp.presentation.scheduled

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.presentation.chat.DateTimePickerDialog
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import java.time.ZoneId

/** Диалог правки отложенного SMS: текст и время (через системный выбор даты и времени). */
@Composable
internal fun ScheduledEditHost(
    item: ScheduledMessage?,
    onDismiss: () -> Unit,
    onSave: (ScheduledMessage) -> Unit,
) {
    if (item == null) return
    var edited by remember(item.id) { mutableStateOf(item) }
    var pickingTime by remember(item.id) { mutableStateOf(false) }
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
                TextButton(
                    onClick = { pickingTime = true },
                    modifier = Modifier.testTag("scheduled_edit_time"),
                ) {
                    Text(stringResource(R.string.scheduled_edit_time, time))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(edited) },
                enabled = edited.body.isNotBlank(),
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
