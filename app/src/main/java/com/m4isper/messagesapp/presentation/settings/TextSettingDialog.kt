package com.m4isper.messagesapp.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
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
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Многострочный диалог текстовой настройки: поле, подсказка, сохранение и очистка. */
@Composable
internal fun TextSettingDialog(
    initial: String,
    title: String,
    hint: String,
    clearLabel: String,
    testTag: String,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("${testTag}_dialog"),
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { value -> text = value },
                    modifier = Modifier.fillMaxWidth().testTag("${testTag}_field"),
                    minLines = DIALOG_MIN_LINES,
                    maxLines = DIALOG_MAX_LINES,
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.xs),
                )
                if (initial.isNotBlank()) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("${testTag}_clear"),
                    ) {
                        Text(clearLabel)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("${testTag}_save"),
            ) {
                Text(stringResource(R.string.customize_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("${testTag}_cancel"),
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private const val DIALOG_MIN_LINES = 3
private const val DIALOG_MAX_LINES = 5
