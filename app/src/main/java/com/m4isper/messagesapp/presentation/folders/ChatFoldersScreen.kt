package com.m4isper.messagesapp.presentation.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.domain.model.ChatFolders
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Управление папками чатов: список с порядком, переименованием, удалением и созданием. */
@Composable
fun ChatFoldersScreen(
    onBack: () -> Unit,
    showBackButton: Boolean,
    modifier: Modifier = Modifier,
    viewModel: ChatFoldersViewModel = metroViewModel(),
) {
    val spacing = LocalSpacing.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val folders = uiState.folders.folders
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<ChatFolder?>(null) }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("chat_folders_screen"),
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.chat_folders_title),
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "chat_folders_back",
            )
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = spacing.s),
            ) {
                Text(
                    text = stringResource(R.string.chat_folders_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.m, vertical = spacing.s),
                )
                if (folders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chat_folders_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                            Modifier
                                .padding(horizontal = spacing.m, vertical = spacing.m)
                                .testTag("chat_folders_empty"),
                    )
                } else {
                    folders.forEachIndexed { index, folder ->
                        FolderCard(
                            folder = folder,
                            canMoveUp = index > 0,
                            canMoveDown = index < folders.lastIndex,
                            onMoveUp = { viewModel.move(folder.id, up = true) },
                            onMoveDown = { viewModel.move(folder.id, up = false) },
                            onRename = { renaming = folder },
                            onDelete = { viewModel.delete(folder.id) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.m, vertical = spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { value -> newName = value.take(ChatFolders.MAX_NAME_LENGTH) },
                        label = { Text(stringResource(R.string.customize_folder_new)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("chat_folder_add_name"),
                    )
                    Button(
                        onClick = {
                            viewModel.create(newName)
                            newName = ""
                        },
                        enabled = newName.isNotBlank() && folders.size < ChatFolders.MAX_FOLDERS,
                        modifier = Modifier.testTag("chat_folder_add"),
                    ) {
                        Text(stringResource(R.string.customize_folder_create))
                    }
                }
            }
        }
    }
    renaming?.let { folder ->
        RenameFolderDialog(
            current = folder.name,
            onSave = { name ->
                viewModel.rename(folder.id, name)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }
}

@Composable
private fun FolderCard(
    folder: ChatFolder,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("chat_folder_item"),
    ) {
        Row(
            modifier = Modifier.padding(start = spacing.m, top = spacing.xs, bottom = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.testTag("chat_folder_move_up"),
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.chat_folder_move_up),
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.testTag("chat_folder_move_down"),
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.chat_folder_move_down),
                )
            }
            IconButton(
                onClick = onRename,
                modifier = Modifier.testTag("chat_folder_edit"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.chat_folder_edit),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("chat_folder_delete"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.customize_folder_delete, folder.name),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun RenameFolderDialog(
    current: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_folder_rename_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { value -> name = value.take(ChatFolders.MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.customize_folder_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("chat_folder_rename_field"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("chat_folder_rename_save"),
            ) {
                Text(stringResource(R.string.customize_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
