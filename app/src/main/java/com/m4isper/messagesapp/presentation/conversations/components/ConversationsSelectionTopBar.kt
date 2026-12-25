package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R

/** Верхняя панель режима выбора диалогов: счётчик и пакетные действия. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsSelectionTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onAssignFolder: () -> Unit = {},
    onArchive: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit = {},
    onUnpin: () -> Unit = {},
    onMute: () -> Unit = {},
    onUnmute: () -> Unit = {},
    onClearFolder: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hasSelection = selectedCount > 0
    var menuOpen by remember { mutableStateOf(false) }
    TopAppBar(
        modifier = modifier.testTag("conversations_selection_top_bar"),
        navigationIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("selection_close"),
            ) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
            }
        },
        title = {
            Text(
                text = stringResource(R.string.selection_count, selectedCount),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        actions = {
            IconButton(
                onClick = onAssignFolder,
                enabled = hasSelection,
                modifier = Modifier.testTag("selection_folder"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = stringResource(R.string.conversations_move_to_folder),
                )
            }
            IconButton(
                onClick = onArchive,
                enabled = hasSelection,
                modifier = Modifier.testTag("selection_archive"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Archive,
                    contentDescription = stringResource(R.string.conversations_menu_archive),
                )
            }
            IconButton(
                onClick = onMarkRead,
                enabled = hasSelection,
                modifier = Modifier.testTag("selection_mark_read"),
            ) {
                Icon(
                    imageVector = Icons.Filled.DoneAll,
                    contentDescription = stringResource(R.string.notification_action_mark_read),
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = hasSelection,
                modifier = Modifier.testTag("selection_delete"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.conversations_menu_delete),
                )
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    enabled = hasSelection,
                    modifier = Modifier.testTag("selection_more"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    SelectionMenuItem(
                        label = stringResource(R.string.conversations_menu_pin),
                        testTag = "selection_pin",
                    ) {
                        menuOpen = false
                        onPin()
                    }
                    SelectionMenuItem(
                        label = stringResource(R.string.conversations_menu_unpin),
                        testTag = "selection_unpin",
                    ) {
                        menuOpen = false
                        onUnpin()
                    }
                    SelectionMenuItem(
                        label = stringResource(R.string.conversations_menu_mute),
                        testTag = "selection_mute",
                    ) {
                        menuOpen = false
                        onMute()
                    }
                    SelectionMenuItem(
                        label = stringResource(R.string.conversations_menu_unmute),
                        testTag = "selection_unmute",
                    ) {
                        menuOpen = false
                        onUnmute()
                    }
                    SelectionMenuItem(
                        label = stringResource(R.string.conversations_clear_folder),
                        testTag = "selection_clear_folder",
                    ) {
                        menuOpen = false
                        onClearFolder()
                    }
                }
            }
        },
    )
}

@Composable
private fun SelectionMenuItem(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    )
}
