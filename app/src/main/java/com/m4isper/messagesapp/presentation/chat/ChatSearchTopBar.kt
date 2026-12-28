package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.ui.theme.LocalSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchesCount: Int,
    currentIndex: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val textState = rememberTextFieldState(initialText = query)
    val inputFocusRequester = remember { FocusRequester() }
    // Панель поиска появляется уже готовой к вводу — и по нажатию иконки, и по Ctrl+F.
    LaunchedEffect(Unit) {
        ignoreFailure { inputFocusRequester.requestFocus() }
    }
    val latestQuery = rememberUpdatedState(query)
    val latestOnQueryChange = rememberUpdatedState(onQueryChange)
    // Текст, который уже отправлен владельцу: запоздавший внешний query не должен
    // затирать символы, набранные быстрее, чем пришло обновление состояния.
    val lastReportedQuery = remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        if (query != lastReportedQuery.value && textState.text.toString() != query) {
            textState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect { text ->
            if (text != latestQuery.value) {
                lastReportedQuery.value = text
                latestOnQueryChange.value(text)
            }
        }
    }
    TopAppBar(
        navigationIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("chat_search_close"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        },
        title = {
            BasicTextField(
                state = textState,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .testTag("chat_search_input"),
                decorator = { innerTextField ->
                    Box {
                        if (textState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.chat_search_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                // Панель поиска фиксированной высоты: при крупном шрифте
                                // подсказка не переносится, иначе вылезает за пределы панели.
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        },
        actions = {
            if (query.isNotBlank()) {
                Text(
                    text = stringResource(R.string.chat_search_counter, currentIndex, matchesCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = spacing.xs),
                )
            }
            IconButton(
                onClick = onPrev,
                enabled = matchesCount > 0,
                modifier = Modifier.testTag("chat_search_prev"),
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.chat_search_prev),
                )
            }
            IconButton(
                onClick = onNext,
                enabled = matchesCount > 0,
                modifier = Modifier.testTag("chat_search_next"),
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.chat_search_next),
                )
            }
        },
    )
}

/** Верхняя панель выбора нескольких сообщений: копировать, поделиться, удалить. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatSelectionTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    onDelete: () -> Unit,
) {
    val hasSelection = selectedCount > 0
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose, modifier = Modifier.testTag("chat_selection_close")) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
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
                onClick = onForward,
                enabled = hasSelection,
                modifier = Modifier.testTag("chat_selection_forward"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Forward,
                    contentDescription = stringResource(R.string.chat_selection_forward),
                )
            }
            IconButton(onClick = onCopy, enabled = hasSelection, modifier = Modifier.testTag("chat_selection_copy")) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.chat_message_menu_copy),
                )
            }
            IconButton(onClick = onShare, enabled = hasSelection, modifier = Modifier.testTag("chat_selection_share")) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.action_share),
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = hasSelection,
                modifier = Modifier.testTag("chat_selection_delete"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.chat_message_menu_delete),
                )
            }
        },
    )
}
