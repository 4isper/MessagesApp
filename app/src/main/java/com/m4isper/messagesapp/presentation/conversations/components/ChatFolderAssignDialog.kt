package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Диалог назначения выбранных чатов в папку (или снятия папки). */
@Composable
fun ChatFolderAssignDialog(
    folders: List<ChatFolder>,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.conversations_move_to_folder)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                FolderAssignRow(
                    label = stringResource(R.string.customize_folder_none),
                    testTag = "folder_assign_none",
                    onClick = { onPick(null) },
                )
                folders.forEach { folder ->
                    FolderAssignRow(
                        label = folder.name,
                        testTag = "folder_assign_${folder.id}",
                        onClick = { onPick(folder.id) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
        modifier = Modifier.testTag("folder_assign_dialog"),
    )
}

@Composable
private fun FolderAssignRow(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    androidx.compose.foundation.layout.Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable(onClick = onClick)
                .heightIn(min = spacing.xxl + spacing.xl)
                .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.s),
        )
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
