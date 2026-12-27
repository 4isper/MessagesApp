package com.m4isper.messagesapp.ui.previews

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.presentation.chat.components.MessageBubble
import com.m4isper.messagesapp.presentation.chat.components.MessageComposer
import com.m4isper.messagesapp.presentation.conversations.components.ConversationRow
import com.m4isper.messagesapp.ui.components.LocalSwipeActions
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme

private val previewConversation =
    ConversationSummary(
        threadId = 1L,
        participants = listOf(Participant(address = "+79990001122", contactId = 1L, displayName = "Анна")),
        snippet = "Ваш код подтверждения 1234",
        dateMillis = 1_700_000_000_000L,
        unreadCount = 2,
        messageCount = 12,
        draft = null,
    )

private fun previewMessage(
    outgoing: Boolean,
    status: MessageStatus,
    body: String = "Привет! Как дела?",
    delivery: DeliveryState? = null,
): Message =
    Message(
        id = 1L,
        threadId = 1L,
        address = "+79990001122",
        body = body,
        timestampMillis = 1_700_000_000_000L,
        direction = if (outgoing) MessageDirection.OUTGOING else MessageDirection.INCOMING,
        status = status,
        isRead = true,
        senderLabel = "Анна",
        delivery = delivery,
    )

@Preview(name = "Bubble incoming", showBackground = true)
@Composable
private fun IncomingBubblePreview() {
    MessagesAppTheme(dynamicColor = false) {
        MessageBubble(
            message = previewMessage(outgoing = false, status = MessageStatus.RECEIVED),
            onRetry = {},
            onCopy = {},
            onDelete = {},
            showSender = true,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
    }
}

@Preview(name = "Bubble outgoing delivered", showBackground = true)
@Composable
private fun OutgoingBubblePreview() {
    MessagesAppTheme(dynamicColor = false) {
        MessageBubble(
            message = previewMessage(outgoing = true, status = MessageStatus.SENT, delivery = DeliveryState.DELIVERED),
            onRetry = {},
            onCopy = {},
            onDelete = {},
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
    }
}

@Preview(name = "Bubble failed", showBackground = true)
@Composable
private fun FailedBubblePreview() {
    MessagesAppTheme(dynamicColor = false) {
        MessageBubble(
            message = previewMessage(outgoing = true, status = MessageStatus.FAILED, body = "Не ушло"),
            onRetry = {},
            onCopy = {},
            onDelete = {},
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        )
    }
}

@Preview(name = "Conversation row", showBackground = true)
@Composable
private fun ConversationRowPreview() {
    MessagesAppTheme(dynamicColor = false) {
        CompositionLocalProvider(
            LocalSwipeActions provides SwipeActions(start = SwipeAction.ARCHIVE, end = SwipeAction.DELETE),
        ) {
            ConversationRow(
                conversation = previewConversation,
                onClick = {},
                onDelete = {},
                onToggleArchive = {},
                onMarkRead = {},
                onMarkUnread = {},
                onTogglePin = {},
                onToggleMute = {},
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
    }
}

@Preview(name = "Composer", showBackground = true)
@Composable
private fun ComposerPreview() {
    MessagesAppTheme(dynamicColor = false) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MessageComposer(
                draft = "Черновик сообщения",
                onDraftChange = {},
                onSend = {},
                sending = false,
                onAddClick = {},
                simBadgeLabel = "Рабочая",
                onSimBadgeClick = {},
            )
        }
    }
}
