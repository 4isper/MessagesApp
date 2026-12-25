package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.AutoReply

/** Диалог своего текста автоответа для одного чата: пустое значение возвращает общий текст. */
@Composable
internal fun ChatAutoReplyTextDialog(
    initial: String,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_auto_reply_text_dialog_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.chat_auto_reply_text_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { value -> text = value.take(AutoReply.MAX_TEXT_LENGTH) },
                    label = { Text(stringResource(R.string.chat_auto_reply_text_title)) },
                    modifier = Modifier.fillMaxWidth().testTag("chat_auto_reply_text_input"),
                )
                if (initial.isNotBlank()) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("chat_auto_reply_text_clear"),
                    ) {
                        Text(stringResource(R.string.chat_auto_reply_text_clear))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim()) },
                modifier = Modifier.testTag("chat_auto_reply_text_save"),
            ) {
                Text(stringResource(R.string.scheduled_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
        modifier = Modifier.testTag("chat_auto_reply_text_dialog"),
    )
}
