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
import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.ui.components.chatAvatarColors
import com.m4isper.messagesapp.ui.components.customChatColors
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Диалог локального оформления чата: имя, заметка и цвет аватара. */
@Composable
internal fun ConversationCustomizationDialog(
    titlePlaceholder: String,
    current: ConversationCustomization,
    onSave: (ConversationCustomization) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var name by remember { mutableStateOf(current.title) }
    var note by remember { mutableStateOf(current.note) }
    var colorIndex by remember { mutableStateOf(current.colorIndex) }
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
