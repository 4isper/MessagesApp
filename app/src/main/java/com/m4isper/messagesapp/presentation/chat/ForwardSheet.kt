package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.components.ConversationAvatar
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Лист «Переслать в…»: выбирает диалог, в композер которого попадёт текст сообщения. */
@Composable
fun ForwardSheet(
    targets: List<ConversationSummary>,
    onPick: (ConversationSummary) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("forward_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_forward_title),
            style = MaterialTheme.typography.titleLarge,
        )
        if (targets.isEmpty()) {
            Text(
                text = stringResource(R.string.chat_forward_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.m),
            )
            return@AppBottomSheet
        }
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.s)
                    .heightIn(max = FORWARD_LIST_MAX_HEIGHT)
                    .testTag("forward_targets"),
        ) {
            items(items = targets, key = { option -> option.threadId }) { option ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(option) }
                            .padding(vertical = spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ConversationAvatar(conversation = option)
                    Spacer(modifier = Modifier.width(spacing.m))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text =
                                option.title
                                    .ifBlank {
                                        stringResource(
                                            R.string.conversation_unknown,
                                        )
                                    }.displayLabel(),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val address =
                            option.primary
                                ?.address
                                .orEmpty()
                                .displayLabel()
                        if (address.isNotBlank() && address != option.title) {
                            Text(
                                text = address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val FORWARD_LIST_MAX_HEIGHT = 420.dp
