package com.m4isper.messagesapp.presentation.chat.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.sms.SmsEncoding
import com.m4isper.messagesapp.domain.sms.smsSegmentsOf
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Нижняя панель переписки: контекстная лента (слот [tray]), строка ввода с «+» и
 * отправкой, а под ней — служебная строка со счётчиком и бейджем SIM при нескольких картах.
 * Инсеты клавиатуры и навигационной панели применяются внутри фона Surface,
 * поэтому панель непрозрачна до самого низа экрана и контент под ней не просвечивает.
 */
@Composable
fun MessageComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onAddClick: (() -> Unit)? = null,
    onMicClick: (() -> Unit)? = null,
    attachments: List<MmsAttachmentDraft> = emptyList(),
    isAttaching: Boolean = false,
    subject: String = "",
    tray: (@Composable () -> Unit)? = null,
    simBadgeLabel: String? = null,
    onSimBadgeClick: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier =
                Modifier.windowInsetsPadding(
                    WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom),
                ),
        ) {
            tray?.invoke()
            ComposerRow(
                draft = draft,
                onDraftChange = onDraftChange,
                onSend = onSend,
                sending = sending,
                focusRequester = focusRequester,
                onAddClick = onAddClick,
                onMicClick = onMicClick,
                hasAttachments = attachments.isNotEmpty(),
                hasSubject = subject.isNotBlank(),
                isAttaching = isAttaching,
            )
            ComposerSupportingLine(
                draft = draft,
                attachments = attachments,
                subject = subject,
                simBadgeLabel = simBadgeLabel,
                onSimBadgeClick = onSimBadgeClick,
            )
        }
    }
}

/** Строка поля ввода и двух действий: «+» слева и отправка/микрофон справа. */
@Composable
private fun ComposerRow(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
    focusRequester: FocusRequester?,
    onAddClick: (() -> Unit)?,
    onMicClick: (() -> Unit)?,
    hasAttachments: Boolean,
    hasSubject: Boolean,
    isAttaching: Boolean,
) {
    val spacing = LocalSpacing.current
    val showMic =
        shouldShowMic(
            draft = draft,
            hasAttachments = hasAttachments,
            hasSubject = hasSubject,
            sending = sending,
            isAttaching = isAttaching,
            hasMicCallback = onMicClick != null,
        )
    val sendEnabled =
        canSend(
            draft = draft,
            hasAttachments = hasAttachments,
            hasSubject = hasSubject,
            sending = sending,
            isAttaching = isAttaching,
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = spacing.m, end = spacing.m, top = spacing.s),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (onAddClick != null) {
            Box(modifier = Modifier.padding(bottom = spacing.xs)) {
                FilledTonalIconButton(
                    onClick = onAddClick,
                    enabled = !sending && !isAttaching,
                    modifier = Modifier.size(COMPOSER_BUTTON_SIZE).testTag("chat_add"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.chat_add_action),
                    )
                }
            }
            Spacer(modifier = Modifier.width(spacing.s))
        }
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            placeholder = { Text(stringResource(R.string.chat_input_placeholder)) },
            shape = MaterialTheme.shapes.large,
            maxLines = MAX_INPUT_LINES,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
            modifier =
                Modifier
                    .weight(1f)
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .testTag("chat_input"),
        )
        Spacer(modifier = Modifier.width(spacing.s))
        Box(modifier = Modifier.padding(bottom = spacing.xs)) {
            ComposerTrailingAction(
                showMic = showMic,
                onMicClick = onMicClick,
                onSend = onSend,
                sendEnabled = sendEnabled,
                sending = sending,
            )
        }
    }
}

/** Кнопка справа: микрофон в пустом поле, иначе отправка (со спиннером во время отправки). */
@Composable
private fun ComposerTrailingAction(
    showMic: Boolean,
    onMicClick: (() -> Unit)?,
    onSend: () -> Unit,
    sendEnabled: Boolean,
    sending: Boolean,
) {
    if (showMic && onMicClick != null) {
        FilledIconButton(
            onClick = onMicClick,
            shape = CircleShape,
            modifier = Modifier.size(COMPOSER_BUTTON_SIZE).testTag("chat_mic"),
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = stringResource(R.string.chat_record_action),
            )
        }
    } else {
        FilledIconButton(
            onClick = onSend,
            enabled = sendEnabled,
            shape = CircleShape,
            modifier = Modifier.size(COMPOSER_BUTTON_SIZE).testTag("chat_send"),
        ) {
            if (sending) {
                CircularProgressIndicator(
                    color = LocalContentColor.current,
                    strokeWidth = SEND_PROGRESS_STROKE,
                    modifier = Modifier.size(SEND_PROGRESS_SIZE).testTag("chat_send_progress"),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.chat_send),
                )
            }
        }
    }
}

private fun shouldShowMic(
    draft: String,
    hasAttachments: Boolean,
    hasSubject: Boolean,
    sending: Boolean,
    isAttaching: Boolean,
    hasMicCallback: Boolean,
): Boolean = hasMicCallback && draft.isBlank() && !hasAttachments && !hasSubject && !sending && !isAttaching

private fun canSend(
    draft: String,
    hasAttachments: Boolean,
    hasSubject: Boolean,
    sending: Boolean,
    isAttaching: Boolean,
): Boolean = (draft.isNotBlank() || hasAttachments || hasSubject) && !sending && !isAttaching

/** Служебная строка под полем: счётчик слева и бейдж SIM справа (при нескольких SIM). */
@Composable
private fun ComposerSupportingLine(
    draft: String,
    attachments: List<MmsAttachmentDraft>,
    subject: String,
    simBadgeLabel: String?,
    onSimBadgeClick: (() -> Unit)?,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m)
                .padding(bottom = spacing.s)
                .heightIn(min = SUPPORTING_LINE_MIN_HEIGHT)
                .testTag("chat_supporting_line"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            ComposerCounter(draft = draft, attachments = attachments, subject = subject)
        }
        if (simBadgeLabel != null && onSimBadgeClick != null) {
            SimBadge(label = simBadgeLabel, onClick = onSimBadgeClick)
        }
    }
}

/** Счётчик режима: SMS-части для текста или вес MMS при вложениях/теме. */
@Composable
private fun ComposerCounter(
    draft: String,
    attachments: List<MmsAttachmentDraft>,
    subject: String,
) {
    val mmsMode = attachments.isNotEmpty() || subject.isNotBlank()
    when {
        mmsMode && (attachments.isNotEmpty() || draft.isNotBlank()) ->
            MmsCounterLine(draft = draft, attachments = attachments)
        !mmsMode && draft.isNotBlank() -> SmsCounterLine(draft = draft)
    }
}

/** Счётчик SMS под полем ввода: части и остаток символов в последней части. */
@Composable
private fun SmsCounterLine(draft: String) {
    val segments = remember(draft) { smsSegmentsOf(draft) }
    val unicode = segments.encoding == SmsEncoding.UCS2
    val text =
        stringResource(
            if (unicode) R.string.chat_sms_counter_unicode else R.string.chat_sms_counter,
            segments.parts,
            segments.remainingInLastPart,
        )
    val a11y = stringResource(R.string.chat_sms_counter_a11y, segments.parts, segments.remainingInLastPart)
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .testTag("chat_sms_counter")
                .clearAndSetSemantics { contentDescription = a11y },
    )
}

/** Вес MMS: текст в UTF-8 и вложения относительно лимита отправки. */
@Composable
private fun MmsCounterLine(
    draft: String,
    attachments: List<MmsAttachmentDraft>,
) {
    val context = LocalContext.current
    val payloadBytes = remember(draft, attachments) { MmsLimits.payloadBytes(draft, attachments) }
    val size = remember(context, payloadBytes) { Formatter.formatShortFileSize(context, payloadBytes) }
    val limit = remember(context) { Formatter.formatShortFileSize(context, MmsLimits.MAX_PAYLOAD_BYTES.toLong()) }
    Text(
        text = stringResource(R.string.chat_mms_counter, size, limit),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("chat_sms_counter"),
    )
}

private const val MAX_INPUT_LINES = 5
private val COMPOSER_BUTTON_SIZE = 48.dp
private val SUPPORTING_LINE_MIN_HEIGHT = 20.dp
private val SEND_PROGRESS_SIZE = 20.dp
private val SEND_PROGRESS_STROKE = 2.dp
