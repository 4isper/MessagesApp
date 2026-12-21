package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Лист нового сообщения: один или несколько номеров получателей и переход к переписке. */
@Composable
fun NewMessageDialog(
    onDismiss: () -> Unit,
    onStart: (List<String>) -> Unit,
    prefill: String? = null,
) {
    val spacing = LocalSpacing.current
    var phone by rememberSaveable { mutableStateOf("") }
    val recipients = parseRecipients(phone)
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("new_message_sheet"),
    ) {
        Text(
            text = stringResource(R.string.new_message_title),
            style = MaterialTheme.typography.titleLarge,
        )
        if (!prefill.isNullOrBlank()) {
            Text(
                text = prefill,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = PREFILL_PREVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.s)
                        .testTag("new_message_prefill"),
            )
        }
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(stringResource(R.string.new_message_phone_label)) },
            supportingText = { Text(stringResource(R.string.new_message_recipients_hint)) },
            maxLines = MULTI_RECIPIENT_LINES,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions =
                KeyboardActions(
                    onDone = { if (recipients.isNotEmpty()) onStart(recipients) },
                ),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.m)
                    .testTag("new_message_phone"),
        )
        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.s),
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
            TextButton(
                onClick = { onStart(recipients) },
                enabled = recipients.isNotEmpty(),
                modifier = Modifier.testTag("new_message_start"),
            ) {
                Text(stringResource(R.string.new_message_start))
            }
        }
    }
}

/** Разбирает поле получателей: номера через запятую, точку с запятой или новую строку. */
fun parseRecipients(input: String): List<String> =
    input
        .split(RECIPIENT_SEPARATOR)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()

private val RECIPIENT_SEPARATOR = Regex("[,;\\n]+")
private const val MULTI_RECIPIENT_LINES = 3
private const val PREFILL_PREVIEW_LINES = 3
