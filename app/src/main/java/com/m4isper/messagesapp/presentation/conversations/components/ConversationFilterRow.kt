package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.ConversationFilter
import com.m4isper.messagesapp.domain.model.ChatFolder
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Горизонтальная полоса быстрых фильтров над списком диалогов. */
@Composable
fun ConversationFilterRow(
    selected: ConversationFilter,
    onSelect: (ConversationFilter) -> Unit,
    modifier: Modifier = Modifier,
    counts: Map<ConversationFilter, Int> = emptyMap(),
    folders: List<ChatFolder> = emptyList(),
    selectedFolderId: String? = null,
    folderCounts: Map<String, Int> = emptyMap(),
    onSelectFolder: (String?) -> Unit = {},
    showSmartFilters: Boolean = true,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.m, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        if (showSmartFilters) {
            ConversationFilter.entries.forEach { filter ->
                FilterChip(
                    selected = filter == selected,
                    onClick = { onSelect(filter) },
                    label = {
                        val label = stringResource(filter.labelRes)
                        val count = counts[filter] ?: 0
                        Text(if (count > 0) "$label · $count" else label)
                    },
                    modifier = Modifier.testTag("conversation_filter_${filter.name.lowercase()}"),
                )
            }
        }
        folders.forEach { folder ->
            FilterChip(
                selected = folder.id == selectedFolderId,
                onClick = { onSelectFolder(if (folder.id == selectedFolderId) null else folder.id) },
                label = {
                    val count = folderCounts[folder.id] ?: 0
                    Text(if (count > 0) "${folder.name} · $count" else folder.name)
                },
                modifier = Modifier.testTag("conversation_folder_${folder.id}"),
            )
        }
    }
}

private val ConversationFilter.labelRes: Int
    get() =
        when (this) {
            ConversationFilter.ALL -> R.string.conversations_filter_all
            ConversationFilter.UNREAD -> R.string.conversations_filter_unread
            ConversationFilter.CONTACTS -> R.string.conversations_filter_contacts
            ConversationFilter.SERVICES -> R.string.conversations_filter_otp
            ConversationFilter.TRANSACTIONS -> R.string.conversations_filter_transactions
        }
