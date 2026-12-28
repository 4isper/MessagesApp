package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.filterPhoneContacts
import com.m4isper.messagesapp.domain.model.PhoneContact
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Лист нового сообщения: один или несколько номеров получателей и переход к переписке. */
@Composable
fun NewMessageDialog(
    onDismiss: () -> Unit,
    onStart: (List<String>) -> Unit,
    prefill: String? = null,
    contacts: List<PhoneContact> = emptyList(),
    onLoadContacts: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    var phone by rememberSaveable { mutableStateOf("") }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val recipients = parseRecipients(phone)
    if (pickerOpen) {
        ContactsPickerSheet(
            contacts = contacts,
            onDismiss = { pickerOpen = false },
            onPick = { numbers ->
                phone = mergeRecipients(phone, numbers)
                pickerOpen = false
            },
        )
        return
    }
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
        OutlinedButton(
            onClick = {
                onLoadContacts()
                pickerOpen = true
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.m)
                    .testTag("new_message_pick_contacts"),
        ) {
            Icon(imageVector = Icons.Filled.Person, contentDescription = null)
            Text(
                text = stringResource(R.string.new_message_pick_contacts),
                modifier = Modifier.padding(start = spacing.s),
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
                    .padding(top = spacing.s)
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

/** Выбор контактов с номерами: поиск, отметки и добавление выбранных в поле получателей. */
@Composable
private fun ContactsPickerSheet(
    contacts: List<PhoneContact>,
    onDismiss: () -> Unit,
    onPick: (List<String>) -> Unit,
) {
    val spacing = LocalSpacing.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val visible = remember(contacts, query) { filterPhoneContacts(contacts, query) }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("contacts_picker_sheet"),
    ) {
        Text(
            text = stringResource(R.string.contacts_picker_title),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.contacts_picker_search)) },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.s)
                    .testTag("contacts_picker_search"),
        )
        if (visible.isEmpty()) {
            Text(
                text = stringResource(R.string.contacts_picker_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = spacing.l),
            )
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = CONTACTS_LIST_MAX_HEIGHT)
                        .padding(top = spacing.xs),
            ) {
                items(
                    items = visible,
                    key = { contact -> "${contact.contactId}-${contact.phoneNumber}" },
                ) { contact ->
                    ContactOptionRow(
                        contact = contact,
                        checked = contact.phoneNumber in selected,
                        onToggle = {
                            selected =
                                if (contact.phoneNumber in selected) {
                                    selected - contact.phoneNumber
                                } else {
                                    selected + contact.phoneNumber
                                }
                        },
                    )
                }
            }
        }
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
                onClick = { onPick(selected.toList()) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.testTag("contacts_picker_add"),
            ) {
                Text(stringResource(R.string.contacts_picker_add, selected.size))
            }
        }
    }
}

@Composable
private fun ContactOptionRow(
    contact: PhoneContact,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = spacing.xs)
                .testTag("contact_option_${contact.phoneNumber}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(modifier = Modifier.padding(start = spacing.xs)) {
            Text(
                text = contact.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (contact.displayName.isNotBlank()) {
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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

/** Добавляет выбранные в пикере номера к уже введённым получателям без дублей. */
fun mergeRecipients(
    current: String,
    added: List<String>,
): String =
    (parseRecipients(current) + added.map(String::trim).filter(String::isNotEmpty))
        .distinct()
        .joinToString(", ")

private val RECIPIENT_SEPARATOR = Regex("[,;\\n]+")
private const val MULTI_RECIPIENT_LINES = 3
private const val PREFILL_PREVIEW_LINES = 3
private val CONTACTS_LIST_MAX_HEIGHT = 360.dp
