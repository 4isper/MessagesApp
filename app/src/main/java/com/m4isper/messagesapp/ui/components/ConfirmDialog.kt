package com.m4isper.messagesapp.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R

/**
 * Диалог подтверждения: отмена слева, подтверждение справа.
 * [danger] красит подтверждение в `error` — для удаления и других необратимых действий.
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    dismissLabel: String = stringResource(R.string.cancel),
    confirmTestTag: String? = null,
    dismissTestTag: String? = null,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = {
                    // Необратимое действие подтверждают осознанно: отклик заметнее обычного тапа.
                    if (danger) performHapticFeedback(context, HapticImpact.Medium)
                    onConfirm()
                },
                modifier = confirmTestTag?.let { Modifier.testTag(it) } ?: Modifier,
            ) {
                Text(
                    text = confirmLabel,
                    color =
                        if (danger) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = dismissTestTag?.let { Modifier.testTag(it) } ?: Modifier,
            ) {
                Text(dismissLabel)
            }
        },
        modifier = modifier,
    )
}
