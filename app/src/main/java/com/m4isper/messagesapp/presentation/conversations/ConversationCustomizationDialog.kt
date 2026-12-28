package com.m4isper.messagesapp.presentation.conversations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.ui.components.chatAvatarColors
import com.m4isper.messagesapp.ui.components.customChatColors
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Диалог локального оформления чата: имя, заметка, цвет аватара и пользовательская папка. */
@Composable
internal fun ConversationCustomizationDialog(
    titlePlaceholder: String,
    current: ConversationCustomization,
    folders: List<ChatFolder> = emptyList(),
    selectedFolderId: String? = null,
    onFolderSelected: (String?) -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onDeleteFolder: (String) -> Unit = {},
    onSave: (ConversationCustomization) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var name by remember { mutableStateOf(current.title) }
    var note by remember { mutableStateOf(current.note) }
    var colorIndex by remember { mutableStateOf(current.colorIndex) }
    var newFolder by remember { mutableStateOf("") }
    val changed = name.trim() != current.title || note.trim() != current.note || colorIndex != current.colorIndex
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("customize_dialog"),
        title = { Text(stringResource(R.string.customize_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.customize_name_label)) },
                    placeholder = { Text(titlePlaceholder) },
                    supportingText = { Text(stringResource(R.string.customize_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customize_name"),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.customize_note_label)) },
                    supportingText = { Text(stringResource(R.string.customize_note_hint)) },
                    maxLines = NOTE_MAX_LINES,
                    modifier = Modifier.fillMaxWidth().testTag("customize_note"),
                )
                Text(
                    text = stringResource(R.string.customize_color_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val defaultColors = chatAvatarColors(null)
                    ColorSwatch(
                        color = defaultColors.first,
                        selected = colorIndex == null,
                        onClick = { colorIndex = null },
                        testTag = "customize_color_default",
                        label = stringResource(R.string.customize_color_default),
                    )
                    customChatColors.forEachIndexed { index, (color, _) ->
                        ColorSwatch(
                            color = color,
                            selected = colorIndex == index,
                            onClick = { colorIndex = index },
                            testTag = "customize_color_$index",
                            label = "${stringResource(R.string.customize_color_label)} ${index + 1}",
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.customize_folder_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { onFolderSelected(null) },
                        label = { Text(stringResource(R.string.customize_folder_none)) },
                        modifier = Modifier.testTag("customize_folder_none"),
                    )
                    folders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolderId == folder.id,
                            onClick = { onFolderSelected(folder.id) },
                            label = { Text(folder.name, maxLines = 1) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription =
                                        stringResource(R.string.customize_folder_delete, folder.name),
                                    modifier =
                                        Modifier
                                            .size(FilterChipDefaults.IconSize)
                                            .clickable { onDeleteFolder(folder.id) }
                                            .testTag("customize_folder_delete_${folder.id}"),
                                )
                            },
                            modifier = Modifier.testTag("customize_folder_${folder.id}"),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newFolder,
                        onValueChange = { value -> newFolder = value.take(ChatFolders.MAX_NAME_LENGTH) },
                        label = { Text(stringResource(R.string.customize_folder_new)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("customize_folder_new"),
                    )
                    TextButton(
                        onClick = {
                            onCreateFolder(newFolder)
                            newFolder = ""
                        },
                        enabled = newFolder.isNotBlank(),
                        modifier = Modifier.testTag("customize_folder_create"),
                    ) {
                        Text(stringResource(R.string.customize_folder_create))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(ConversationCustomization(name, note, colorIndex)) },
                modifier = Modifier.testTag("customize_save"),
            ) {
                Text(stringResource(R.string.customize_save))
            }
        },
        dismissButton = {
            Row {
                if (changed || !current.isEmpty) {
                    TextButton(
                        onClick = { onSave(ConversationCustomization()) },
                        modifier = Modifier.testTag("customize_reset"),
                    ) {
                        Text(stringResource(R.string.customize_reset))
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("customize_cancel"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
    )
}

@Composable
private fun ColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    label: String,
) {
    Box(
        modifier =
            Modifier
                .size(SWATCH_SIZE)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) SWATCH_SELECTED_BORDER else SWATCH_BORDER,
                    color =
                        if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    shape = CircleShape,
                ).clickable(onClick = onClick)
                .testTag(testTag)
                .semantics {
                    contentDescription = label
                    this.selected = selected
                },
    )
}

private val SWATCH_SIZE = 36.dp
private val SWATCH_BORDER = 1.dp
private val SWATCH_SELECTED_BORDER = 3.dp
private const val NOTE_MAX_LINES = 3
