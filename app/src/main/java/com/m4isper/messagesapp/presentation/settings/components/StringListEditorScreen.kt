package com.m4isper.messagesapp.presentation.settings.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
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
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.adaptive.ReadingColumn
import com.m4isper.messagesapp.ui.components.EmptyState
import com.m4isper.messagesapp.ui.components.ScreenTopBar
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Общий редактор простого списка строк (быстрые ответы, запрещённые слова):
 * карточки со значением и удалением, добавление в диалоге. Один экран на две
 * одинаковые по смыслу настройки.
 */
@Composable
fun StringListEditorScreen(
    title: String,
    items: List<String>,
    emptyTitle: String,
    emptySubtitle: String,
    addLabel: String,
    inputLabel: String,
    saveLabel: String,
    deleteContentDescription: String,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    var showAdd by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("${testTagPrefix}_screen"),
        topBar = {
            ScreenTopBar(
                title = title,
                showBackButton = showBackButton,
                onBack = onBack,
                backTestTag = "${testTagPrefix}_back",
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier.testTag("${testTagPrefix}_add"),
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = addLabel)
            }
        },
    ) { innerPadding ->
        ReadingColumn(modifier = Modifier.padding(innerPadding)) {
            if (items.isEmpty()) {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.List,
                    title = emptyTitle,
                    description = emptySubtitle,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = spacing.s),
                ) {
                    items(items = items, key = { item -> item }) { item ->
                        Card(
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.m, vertical = spacing.xs),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = spacing.m, top = spacing.xs, bottom = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_item"),
                                )
                                Spacer(modifier = Modifier.width(spacing.xs))
                                IconButton(
                                    onClick = { onRemove(item) },
                                    modifier = Modifier.testTag("${testTagPrefix}_delete"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = deleteContentDescription,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showAdd) {
        AddStringDialog(
            title = addLabel,
            inputLabel = inputLabel,
            saveLabel = saveLabel,
            prefix = testTagPrefix,
            onSave = { text ->
                onAdd(text)
                showAdd = false
            },
            onDismiss = { showAdd = false },
        )
    }
}

@Composable
private fun AddStringDialog(
    title: String,
    inputLabel: String,
    saveLabel: String,
    prefix: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(inputLabel) },
                maxLines = MAX_INPUT_LINES,
                modifier = Modifier.fillMaxWidth().testTag("${prefix}_dialog_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim()) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("${prefix}_dialog_save"),
            ) {
                Text(saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

private const val MAX_INPUT_LINES = 3
