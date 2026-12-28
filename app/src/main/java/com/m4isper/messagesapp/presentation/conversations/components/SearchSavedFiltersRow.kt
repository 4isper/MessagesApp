package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Подсказка по операторам и сохранённые фильтры под строкой поиска. */
@Composable
internal fun SearchSavedFiltersRow(
    saved: List<String>,
    currentQuery: String,
    onPick: (String) -> Unit,
    onSave: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val trimmed = currentQuery.trim()
    val canSave = trimmed.isNotEmpty() && saved.none { it.equals(trimmed, ignoreCase = true) }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("search_saved_filters"),
    ) {
        Text(
            text = stringResource(R.string.search_operators_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = spacing.xs),
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            if (canSave) {
                AssistChip(
                    onClick = { onSave(trimmed) },
                    label = { Text(stringResource(R.string.search_save_filter)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(SAVED_FILTER_ICON),
                        )
                    },
                    modifier = Modifier.testTag("search_save_filter"),
                )
            }
            saved.forEachIndexed { index, query ->
                InputChip(
                    selected = false,
                    onClick = { onPick(query) },
                    label = {
                        Text(
                            text = query,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.search_remove_filter),
                            modifier =
                                Modifier
                                    .size(SAVED_FILTER_ICON)
                                    .clickable { onRemove(query) }
                                    .testTag("saved_search_remove_$index"),
                        )
                    },
                    modifier = Modifier.testTag("saved_search_$index"),
                )
            }
        }
    }
}

private val SAVED_FILTER_ICON = 18.dp
