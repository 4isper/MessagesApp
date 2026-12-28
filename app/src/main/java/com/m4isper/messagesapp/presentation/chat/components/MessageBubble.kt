package com.m4isper.messagesapp.presentation.chat.components

import androidx.annotation.StringRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.extractOtpCode
import com.m4isper.messagesapp.domain.model.DeliveryState
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageStatus
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.format.formatMessageTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.components.AppMenu
import com.m4isper.messagesapp.ui.components.AppMenuDivider
import com.m4isper.messagesapp.ui.components.AppMenuItem
import com.m4isper.messagesapp.ui.components.HapticImpact
import com.m4isper.messagesapp.ui.components.performHapticFeedback
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import com.m4isper.messagesapp.ui.theme.PillShape
import java.time.ZoneId

/**
 * Пузырь сообщения: входящие слева, исходящие справа, с временем и статусом.
 * Ширина — по содержимому до [MAX_BUBBLE_WIDTH], мета-строка прижата к концу
 * пузыря. Ссылки, почта и номера в тексте кликабельны; долгое нажатие открывает
 * меню действий (повтор, копировать, поделиться, выделить текст, детали, удалить).
 * Тап по неотправленному пузырю повторяет отправку.
 */
@Suppress("CyclomaticComplexMethod") // Осознанно: пузырь держит обычный, текстовый и пакетный режимы выбора.
@Composable
fun MessageBubble(
    message: Message,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    showSender: Boolean = false,
    selecting: Boolean = false,
    hasSelection: Boolean = false,
    onSelect: () -> Unit = {},
    onExitSelection: () -> Unit = {},
    onShare: () -> Unit = {},
    onForward: () -> Unit = {},
    onDetails: () -> Unit = {},
    onCopyOtp: (String) -> Unit = {},
    starred: Boolean = false,
    onToggleStar: () -> Unit = {},
    pinned: Boolean = false,
    onTogglePinned: () -> Unit = {},
    highlightQuery: String = "",
    batchSelectionMode: Boolean = false,
    batchSelected: Boolean = false,
    onToggleBatchSelect: (() -> Unit)? = null,
    onReply: () -> Unit = {},
) {
    val spacing = LocalSpacing.current
    val outgoing = message.isOutgoing
    val colors = bubbleColors(outgoing, outgoing && message.status == MessageStatus.FAILED)
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val zone = remember { ZoneId.systemDefault() }
    val timeText =
        remember(message.timestampMillis, locale, timePattern) {
            formatMessageTime(message.timestampMillis, zone, locale, timePattern)
        }

    Row(
        modifier = modifier.fillMaxWidth().testTag("bubble_${message.stableKey}"),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
    ) {
        if (outgoing) Spacer(modifier = Modifier.weight(BUBBLE_EDGE_WEIGHT))
        if (batchSelectionMode && !outgoing) {
            BatchSelectMark(selected = batchSelected, threadKey = message.stableKey)
            Spacer(modifier = Modifier.width(spacing.xs))
        }
        Box(modifier = Modifier.weight(BUBBLE_WEIGHT, fill = false)) {
            Column(horizontalAlignment = Alignment.Start) {
                if (showSender && !outgoing) {
                    val sender = message.senderLabel.ifBlank { message.address }.displayLabel()
                    if (sender.isNotBlank()) {
                        Text(
                            text = sender,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .padding(start = spacing.s, bottom = SENDER_GAP)
                                    .testTag("bubble_sender_${message.stableKey}"),
                        )
                    }
                }
                BubbleSurface(
                    message = message,
                    outgoing = outgoing,
                    containerColor = colors.container,
                    contentColor = colors.content,
                    timeText = timeText,
                    selecting = selecting && !batchSelectionMode,
                    hasSelection = hasSelection,
                    highlightQuery = highlightQuery,
                    batchSelectionMode = batchSelectionMode,
                    batchSelected = batchSelected,
                    onToggleBatchSelect = onToggleBatchSelect,
                    onRetry = onRetry,
                    onCopy = onCopy,
                    onShare = onShare,
                    onForward = onForward,
                    onReply = onReply,
                    onDetails = onDetails,
                    onCopyOtp = onCopyOtp,
                    onDelete = onDelete,
                    onSelect = onSelect,
                    onExitSelection = onExitSelection,
                    starred = starred,
                    onToggleStar = onToggleStar,
                    pinned = pinned,
                    onTogglePinned = onTogglePinned,
                )
            }
        }
        if (batchSelectionMode && outgoing) {
            Spacer(modifier = Modifier.width(spacing.xs))
            BatchSelectMark(selected = batchSelected, threadKey = message.stableKey)
        }
        if (!outgoing) Spacer(modifier = Modifier.weight(BUBBLE_EDGE_WEIGHT))
    }
}

private data class BubbleColors(
    val container: Color,
    val content: Color,
)

/** Цвета пузыря: исходящие — primaryContainer, упавшие — errorContainer, входящие — surfaceContainerHigh. */
@Composable
private fun bubbleColors(
    outgoing: Boolean,
    failed: Boolean,
): BubbleColors =
    when {
        !outgoing -> BubbleColors(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
        failed -> BubbleColors(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        else -> BubbleColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
    }

@Suppress("CyclomaticComplexMethod") // Осознанно: поверхность объединяет жесты, меню и оба режима выбора.
@Composable
private fun BubbleSurface(
    message: Message,
    outgoing: Boolean,
    containerColor: Color,
    contentColor: Color,
    timeText: String,
    selecting: Boolean,
    hasSelection: Boolean,
    highlightQuery: String,
    batchSelectionMode: Boolean,
    batchSelected: Boolean,
    onToggleBatchSelect: (() -> Unit)?,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    onReply: () -> Unit,
    onDetails: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onDelete: () -> Unit,
    onSelect: () -> Unit,
    onExitSelection: () -> Unit,
    starred: Boolean,
    onToggleStar: () -> Unit,
    pinned: Boolean,
    onTogglePinned: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val failed = outgoing && message.status == MessageStatus.FAILED
    val shape = bubbleShape(outgoing)
    val otpCode = remember(message.body, outgoing) { if (outgoing) null else extractOtpCode(message.body) }
    val directionLabel =
        stringResource(if (outgoing) R.string.chat_message_outgoing_a11y else R.string.chat_message_incoming_a11y)
    var menuOpen by remember { mutableStateOf(false) }
    val handleTap: () -> Unit = {
        when {
            batchSelectionMode -> onToggleBatchSelect?.invoke()
            hasSelection -> onExitSelection()
            failed -> onRetry()
        }
    }
    val handleLongPress: () -> Unit = {
        when {
            batchSelectionMode -> onToggleBatchSelect?.invoke()
            hasSelection -> onExitSelection()
            else -> {
                performHapticFeedback(context, HapticImpact.Light)
                menuOpen = true
            }
        }
    }
    val clickModifier =
        if (selecting) {
            Modifier
        } else {
            Modifier.combinedClickable(
                onClick = handleTap,
                onLongClick = handleLongPress,
                onLongClickLabel = stringResource(R.string.chat_message_actions_a11y),
                onClickLabel = if (failed) stringResource(R.string.chat_retry_action) else null,
            )
        }
    Box {
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = shape,
            modifier =
                Modifier
                    .widthIn(max = MAX_BUBBLE_WIDTH)
                    .clip(shape)
                    .then(clickModifier)
                    .semantics {
                        stateDescription = directionLabel
                        // В пакетном выборе TalkBack должен объявлять, выбрано ли сообщение.
                        if (batchSelectionMode) selected = batchSelected
                    },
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
                BubbleBody(
                    message = message,
                    contentColor = contentColor,
                    selecting = selecting,
                    highlightQuery = highlightQuery,
                    onTap = handleTap,
                    onLongPress = handleLongPress,
                )
                if (otpCode != null) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    OtpCopyChip(
                        code = otpCode,
                        onClick = { onCopyOtp(otpCode) },
                        modifier = Modifier.testTag("bubble_otp_${message.stableKey}"),
                    )
                }
                Spacer(modifier = Modifier.height(spacing.xs))
                BubbleMeta(
                    message = message,
                    timeText = timeText,
                    metaColor = contentColor.copy(alpha = META_ALPHA),
                    starred = starred,
                    pinned = pinned,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
        BubbleMenu(
            expanded = menuOpen,
            message = message,
            failed = failed,
            starred = starred,
            pinned = pinned,
            otpCode = otpCode,
            onCopyOtp = { code ->
                menuOpen = false
                onCopyOtp(code)
            },
            onDismiss = { menuOpen = false },
            onRetry = {
                menuOpen = false
                onRetry()
            },
            onCopy = {
                menuOpen = false
                onCopy()
            },
            onShare = {
                menuOpen = false
                onShare()
            },
            onForward = {
                menuOpen = false
                onForward()
            },
            onReply = {
                menuOpen = false
                onReply()
            },
            onSelect = {
                menuOpen = false
                onSelect()
            },
            onDetails = {
                menuOpen = false
                onDetails()
            },
            onToggleStar = {
                menuOpen = false
                onToggleStar()
            },
            onTogglePinned = {
                menuOpen = false
                onTogglePinned()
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
    message: Message,
    failed: Boolean,
    starred: Boolean,
    pinned: Boolean,
    otpCode: String?,
    onCopyOtp: (String) -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    onReply: () -> Unit,
    onSelect: () -> Unit,
    onDetails: () -> Unit,
    onToggleStar: () -> Unit,
    onTogglePinned: () -> Unit,
    onDelete: () -> Unit,
) {
    val hasText = message.body.isNotBlank()
    AppMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (failed) {
            AppMenuItem(
                text = stringResource(R.string.retry),
                onClick = onRetry,
                icon = Icons.Filled.Refresh,
            )
        }
        if (hasText) {
            AppMenuItem(
                text = stringResource(R.string.chat_message_menu_reply),
                onClick = onReply,
                icon = Icons.AutoMirrored.Filled.Reply,
                modifier = Modifier.testTag("message_reply_action"),
            )
            AppMenuItem(
                text = stringResource(R.string.chat_message_menu_copy),
                onClick = onCopy,
                icon = Icons.Filled.ContentCopy,
            )
            if (otpCode != null) {
                AppMenuItem(
                    text = stringResource(R.string.notification_action_copy_code),
                    onClick = { onCopyOtp(otpCode) },
                    icon = Icons.Filled.ContentCopy,
                    modifier = Modifier.testTag("message_copy_code_action"),
                )
            }
            AppMenuItem(
                text = stringResource(R.string.action_share),
                onClick = onShare,
                icon = Icons.Filled.Share,
            )
            AppMenuItem(
                text = stringResource(R.string.chat_message_menu_forward),
                onClick = onForward,
                icon = Icons.AutoMirrored.Filled.Forward,
            )
            AppMenuItem(
                text = stringResource(R.string.chat_message_menu_select),
                onClick = onSelect,
                icon = Icons.Filled.SelectAll,
            )
        }
        AppMenuItem(
            text =
                stringResource(
                    if (starred) R.string.chat_message_menu_unstar else R.string.chat_message_menu_star,
                ),
            onClick = onToggleStar,
            icon = if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
            modifier = Modifier.testTag("message_star_action"),
        )
        AppMenuItem(
            text = stringResource(if (pinned) R.string.chat_message_menu_unpin else R.string.chat_message_menu_pin),
            onClick = onTogglePinned,
            icon = Icons.Filled.PushPin,
            modifier = Modifier.testTag("message_pin_action"),
        )
        AppMenuItem(
            text = stringResource(R.string.chat_message_menu_details),
            onClick = onDetails,
            icon = Icons.Filled.Info,
        )
        AppMenuDivider()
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
    selecting: Boolean,
    highlightQuery: String,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val bareMms = message.isMms && message.body.isBlank() && message.attachments.isEmpty()
    if (bareMms && message.slides.isEmpty()) {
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
        return
    }
    if (message.attachments.isNotEmpty()) {
        MmsAttachmentStrip(
            attachments = message.attachments,
            contentColor = contentColor,
            modifier = Modifier.testTag("mms_attachments_${message.stableKey}"),
            slides = message.slides,
        )
        if (message.body.isNotBlank()) Spacer(modifier = Modifier.height(spacing.xs))
    }
    val uriHandler = LocalUriHandler.current
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = SEARCH_HIGHLIGHT_ALPHA)
    val linked =
        remember(message.body, contentColor, highlightQuery, highlightColor) {
            linkifyMessage(message.body, contentColor, highlightQuery, highlightColor)
        }
    var layoutResult by remember(message.stableKey) { mutableStateOf<TextLayoutResult?>(null) }
    // Жест читает актуальные layout и колбэки через состояние: иначе pointerInput
    // с ключом linked навсегда запомнил бы layout = null и старые hasSelection/failed.
    val currentLayout = rememberUpdatedState(layoutResult)
    val currentOnTap = rememberUpdatedState(onTap)
    val currentOnLongPress = rememberUpdatedState(onLongPress)
    val gestureModifier =
        if (selecting) {
            Modifier
        } else {
            Modifier.pointerInput(linked) {
                detectTapGestures(
                    onTap = { position ->
                        val link = linkAtTap(linked.links, currentLayout.value, position)
                        if (link != null) {
                            ignoreFailure { uriHandler.openUri(link.url) }
                        } else {
                            currentOnTap.value()
                        }
                    },
                    onLongPress = { currentOnLongPress.value() },
                )
            }
        }
    val body: @Composable () -> Unit = {
        Text(
            text = linked.text,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            onTextLayout = { layoutResult = it },
            modifier = Modifier.testTag("bubble_body_${message.stableKey}").then(gestureModifier),
        )
    }
    if (selecting) {
        SelectionContainer { body() }
    } else {
        body()
    }
}

/** Кнопка «Скопировать код» для входящих SMS с кодом подтверждения. */
@Composable
private fun OtpCopyChip(
    code: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Surface(
        onClick = onClick,
        shape = PillShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.s, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(OTP_ICON_SIZE),
            )
            Spacer(modifier = Modifier.width(spacing.xs))
            Text(
                text = stringResource(R.string.chat_otp_copy, code),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BubbleMeta(
    message: Message,
    timeText: String,
    metaColor: Color,
    starred: Boolean,
    pinned: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val failed = message.isOutgoing && message.status == MessageStatus.FAILED
    val notDelivered =
        message.isOutgoing && message.status == MessageStatus.SENT && message.delivery == DeliveryState.FAILED
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (pinned) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = stringResource(R.string.chat_pinned_label),
                tint = metaColor,
                modifier = Modifier.size(STAR_ICON_SIZE),
            )
            Spacer(modifier = Modifier.width(STAR_ICON_GAP))
        }
        if (starred) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = stringResource(R.string.chat_message_starred_a11y),
                tint = metaColor,
                modifier = Modifier.size(STAR_ICON_SIZE),
            )
            Spacer(modifier = Modifier.width(STAR_ICON_GAP))
        }
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = metaColor,
            maxLines = 1,
        )
        when {
            failed -> {
                Spacer(modifier = Modifier.width(spacing.xs))
                ErrorStatus(
                    text =
                        stringResource(R.string.chat_status_failed) + RETRY_SEPARATOR + stringResource(R.string.retry),
                    color = MaterialTheme.colorScheme.error,
                    pill = false,
                )
            }
            notDelivered -> {
                Spacer(modifier = Modifier.width(spacing.xs))
                ErrorStatus(
                    text = stringResource(R.string.chat_status_not_delivered),
                    color = MaterialTheme.colorScheme.error,
                    pill = true,
                )
            }
            message.isOutgoing -> {
                Spacer(modifier = Modifier.width(spacing.xs))
                OutgoingStatusIcon(
                    status = message.status,
                    delivery = message.delivery,
                    tint = metaColor,
                )
            }
        }
    }
}

/** Статус ошибки: красный текст с иконкой; у отчёта о доставке — ещё и тональная плашка. */
@Composable
private fun ErrorStatus(
    text: String,
    color: Color,
    pill: Boolean,
) {
    val spacing = LocalSpacing.current
    val content: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(STATUS_ICON_SIZE),
            )
            Spacer(modifier = Modifier.width(ERROR_ICON_GAP))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (pill) {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = PillShape) {
            Box(modifier = Modifier.padding(horizontal = spacing.xs, vertical = ERROR_PILL_VERTICAL)) {
                content()
            }
        }
    } else {
        content()
    }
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
        status == MessageStatus.SENT && delivery == DeliveryState.READ ->
            StatusIcon(Icons.Filled.DoneAll, R.string.chat_status_read)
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
private val SENDER_GAP = 2.dp
private val ERROR_ICON_GAP = 2.dp
private val ERROR_PILL_VERTICAL = 1.dp
private val OTP_ICON_SIZE = 14.dp
private val STAR_ICON_SIZE = 12.dp
private val STAR_ICON_GAP = 3.dp
private val BATCH_MARK_SIZE = 24.dp
private const val SEARCH_HIGHLIGHT_ALPHA = 0.24f
private const val META_ALPHA = 0.9f
private const val RETRY_SEPARATOR = " · "
private const val BUBBLE_EDGE_WEIGHT = 0.14f
private const val BUBBLE_WEIGHT = 0.86f
