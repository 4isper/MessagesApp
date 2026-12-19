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
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Лист нового сообщения: номер получателя и переход в пустую переписку. */
@Composable
fun NewMessageDialog(
    onDismiss: () -> Unit,
    onStart: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    var phone by rememberSaveable { mutableStateOf("") }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("new_message_sheet"),
    ) {
        Text(
            text = stringResource(R.string.new_message_title),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(stringResource(R.string.new_message_phone_label)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions =
                KeyboardActions(
                    onDone = { if (phone.isNotBlank()) onStart(phone.trim()) },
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
                onClick = { onStart(phone.trim()) },
                enabled = phone.isNotBlank(),
                modifier = Modifier.testTag("new_message_start"),
            ) {
                Text(stringResource(R.string.new_message_start))
            }
        }
    }
}
