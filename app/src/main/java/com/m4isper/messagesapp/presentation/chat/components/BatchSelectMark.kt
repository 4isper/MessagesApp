package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.ui.theme.BrandIcon

/** Кружок выбора сообщения в режиме пакетных действий. */
@Composable
internal fun BatchSelectMark(
    selected: Boolean,
    threadKey: String,
) {
    BrandIcon(
        imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
        contentDescription = null,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(BATCH_MARK_SIZE).testTag("bubble_select_$threadKey"),
    )
}

private val BATCH_MARK_SIZE = 24.dp
