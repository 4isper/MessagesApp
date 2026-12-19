package com.m4isper.messagesapp.presentation.chat.components

import androidx.annotation.StringRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.presentation.common.format.formatMessageTime
import com.m4isper.messagesapp.ui.components.AppMenu
import com.m4isper.messagesapp.ui.components.AppMenuItem
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.performHapticFeedback
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.ZoneId

/**
 * Пузырь сообщения: входящие слева, исходящие справа, с временем и статусом.
 * Долгое нажатие открывает меню «Копировать / Удалить», тап по неотправленному —
 * повторная отправка.
 */
@Composable
fun MessageBubble(
    message: Message,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outgoing = message.isOutgoing
    val containerColor =
        if (outgoing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    val contentColor =
        if (outgoing) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val timeText =
        remember(message.timestampMillis, locale) {
            formatMessageTime(message.timestampMillis, zone, locale)
        }

    Row(
        modifier = modifier.fillMaxWidth().testTag("bubble_${message.stableKey}"),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
    ) {
        if (outgoing) Spacer(modifier = Modifier.weight(BUBBLE_EDGE_WEIGHT))
        Box(modifier = Modifier.weight(BUBBLE_WEIGHT, fill = false)) {
            BubbleSurface(
                message = message,
                containerColor = containerColor,
                contentColor = contentColor,
                timeText = timeText,
                onRetry = onRetry,
                onCopy = onCopy,
                onDelete = onDelete,
            )
        }
        if (!outgoing) Spacer(modifier = Modifier.weight(BUBBLE_EDGE_WEIGHT))
    }
}

@Composable
private fun BubbleSurface(
    message: Message,
    containerColor: Color,
    contentColor: Color,
    timeText: String,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val outgoing = message.isOutgoing
    val failed = message.status == MessageStatus.FAILED
    val shape = bubbleShape(outgoing)
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = shape,
            modifier =
                Modifier
                    .widthIn(max = MAX_BUBBLE_WIDTH)
                    .clip(shape)
                    .combinedClickable(
                        onClick = { if (failed) onRetry() },
                        onLongClick = {
                            performHapticFeedback(context, HapticImpact.Light)
                            menuOpen = true
                        },
                        onClickLabel = if (failed) stringResource(R.string.chat_retry_action) else null,
                    ),
        ) {
            Column(
                modifier =
                    Modifier.padding(
                        start = spacing.m,
                        end = spacing.m,
                        top = spacing.s,
                        bottom = spacing.xs,
                    ),
            ) {
                BubbleBody(message = message, contentColor = contentColor)
                Spacer(modifier = Modifier.height(spacing.xs))
                BubbleMeta(
                    message = message,
                    timeText = timeText,
                    metaColor = contentColor.copy(alpha = META_ALPHA),
                )
            }
        }
        BubbleMenu(
            expanded = menuOpen,
            hasText = message.body.isNotBlank(),
            onDismiss = { menuOpen = false },
            onCopy = {
                menuOpen = false
                onCopy()
            },
            onDelete = {
                menuOpen = false
                onDelete()
            },
        )
    }
}

@Composable
private fun BubbleMenu(
    expanded: Boolean,
    hasText: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    AppMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (hasText) {
            AppMenuItem(
                text = stringResource(R.string.chat_message_menu_copy),
                onClick = onCopy,
                icon = Icons.Filled.ContentCopy,
            )
        }
        AppMenuItem(
            text = stringResource(R.string.chat_message_menu_delete),
            onClick = onDelete,
            icon = Icons.Filled.Delete,
            destructive = true,
        )
    }
}

private fun bubbleShape(outgoing: Boolean): RoundedCornerShape =
    if (outgoing) {
        RoundedCornerShape(
            topStart = BUBBLE_RADIUS,
            topEnd = BUBBLE_RADIUS,
            bottomStart = BUBBLE_RADIUS,
            bottomEnd = BUBBLE_TAIL_RADIUS,
        )
    } else {
        RoundedCornerShape(
            topStart = BUBBLE_RADIUS,
            topEnd = BUBBLE_RADIUS,
            bottomStart = BUBBLE_TAIL_RADIUS,
            bottomEnd = BUBBLE_RADIUS,
        )
    }

@Composable
private fun BubbleBody(
    message: Message,
    contentColor: Color,
) {
    val spacing = LocalSpacing.current
    if (message.isMms && message.body.isBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                modifier = Modifier.size(META_ICON_SIZE),
            )
            Spacer(modifier = Modifier.width(spacing.s))
            Text(
                text = stringResource(R.string.chat_mms_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
        }
    } else {
        Text(
            text = message.body,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
        )
    }
}

@Composable
private fun BubbleMeta(
    message: Message,
    timeText: String,
    metaColor: Color,
) {
    val spacing = LocalSpacing.current
    val failed = message.status == MessageStatus.FAILED
    val notDelivered =
        message.isOutgoing && message.status == MessageStatus.SENT && message.delivery == DeliveryState.FAILED
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (message.isOutgoing && failed) {
            MetaStatusText(text = stringResource(R.string.chat_status_failed))
            Spacer(modifier = Modifier.width(spacing.xs))
        } else if (notDelivered) {
            MetaStatusText(text = stringResource(R.string.chat_status_not_delivered))
            Spacer(modifier = Modifier.width(spacing.xs))
        }
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = metaColor,
        )
        if (message.isOutgoing) {
            Spacer(modifier = Modifier.width(spacing.xs))
            OutgoingStatusIcon(
                status = message.status,
                delivery = message.delivery,
                tint = if (failed || notDelivered) MaterialTheme.colorScheme.error else metaColor,
            )
        }
    }
}

@Composable
private fun MetaStatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun OutgoingStatusIcon(
    status: MessageStatus,
    delivery: DeliveryState?,
    tint: Color,
) {
    val icon = statusIconOf(status, delivery) ?: return
    Icon(
        imageVector = icon.image,
        contentDescription = stringResource(icon.description),
        tint = tint,
        modifier = Modifier.size(STATUS_ICON_SIZE),
    )
}

private data class StatusIcon(
    val image: ImageVector,
    @StringRes val description: Int,
)

private fun statusIconOf(
    status: MessageStatus,
    delivery: DeliveryState?,
): StatusIcon? =
    when {
        status == MessageStatus.SENDING ->
            StatusIcon(Icons.Outlined.Schedule, R.string.chat_status_sending)
        status == MessageStatus.SENT && delivery == DeliveryState.DELIVERED ->
            StatusIcon(Icons.Filled.DoneAll, R.string.chat_status_delivered)
        status == MessageStatus.SENT && delivery == DeliveryState.FAILED ->
            StatusIcon(Icons.Filled.ErrorOutline, R.string.chat_status_not_delivered)
        status == MessageStatus.SENT ->
            StatusIcon(Icons.Filled.Check, R.string.chat_status_sent)
        status == MessageStatus.FAILED ->
            StatusIcon(Icons.Filled.ErrorOutline, R.string.chat_status_failed)
        else -> null
    }

private val BUBBLE_RADIUS = 16.dp
private val BUBBLE_TAIL_RADIUS = 4.dp
private val MAX_BUBBLE_WIDTH = 420.dp
private val META_ICON_SIZE = 18.dp
private val STATUS_ICON_SIZE = 14.dp
private const val META_ALPHA = 0.72f
private const val BUBBLE_EDGE_WEIGHT = 0.14f
private const val BUBBLE_WEIGHT = 0.86f
