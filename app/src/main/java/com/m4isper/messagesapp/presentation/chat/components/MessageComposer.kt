package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.sms.SmsEncoding
import com.m4isper.messagesapp.domain.sms.smsSegmentsOf
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Нижняя панель переписки: поле ввода и круглая кнопка отправки.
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
    onTemplatesClick: (() -> Unit)? = null,
    onScheduleClick: (() -> Unit)? = null,
    attachments: List<MmsAttachmentDraft> = emptyList(),
    isAttaching: Boolean = false,
    onAttachClick: (() -> Unit)? = null,
    onRemoveAttachment: (Int) -> Unit = {},
    subject: String = "",
    subjectVisible: Boolean = false,
    onSubjectChange: (String) -> Unit = {},
    onHideSubject: (() -> Unit)? = null,
    replyTo: ReplyPreview? = null,
    onCancelReply: (() -> Unit)? = null,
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
            if (replyTo != null) {
                ReplyStrip(replyTo = replyTo, onCancel = onCancelReply)
            }
            if (attachments.isNotEmpty()) {
                DraftAttachmentStrip(attachments = attachments, onRemove = onRemoveAttachment)
            }
            if (subjectVisible) {
                SubjectField(
                    subject = subject,
                    onSubjectChange = onSubjectChange,
                    onHideSubject = onHideSubject,
                )
            }
            ComposerRow(
                draft = draft,
                onDraftChange = onDraftChange,
                onSend = onSend,
                sending = sending,
                focusRequester = focusRequester,
                onTemplatesClick = onTemplatesClick,
                onScheduleClick = onScheduleClick,
                hasAttachments = attachments.isNotEmpty(),
                hasSubject = subject.isNotBlank(),
                isAttaching = isAttaching,
                onAttachClick = onAttachClick,
            )
            if (attachments.isEmpty() && subject.isBlank() && draft.isNotBlank()) {
                SmsCounterLine(draft = draft)
            }
        }
    }
}

/** Сообщение, на которое пользователь отвечает: имя автора и начало текста. */
data class ReplyPreview(
    val sender: String,
    val text: String,
)

/** Полоса ответа над полем ввода: автор, цитата и крестик отмены. */
@Composable
private fun ReplyStrip(
    replyTo: ReplyPreview,
    onCancel: (() -> Unit)?,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = spacing.m, end = spacing.xs, top = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Reply,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(REPLY_ICON_SIZE),
        )
        Spacer(modifier = Modifier.width(spacing.s))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = replyTo.sender,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = replyTo.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("chat_reply_preview"),
            )
        }
        if (onCancel != null) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.size(ACTION_BUTTON_SIZE).testTag("chat_reply_cancel"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.chat_reply_cancel),
                )
            }
        }
    }
}

/** Строка поля ввода и кнопок; вынесена из-за лимита длины функции. */
@Composable
private fun ComposerRow(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
    focusRequester: FocusRequester?,
    onTemplatesClick: (() -> Unit)?,
    onScheduleClick: (() -> Unit)?,
    hasAttachments: Boolean,
    hasSubject: Boolean,
    isAttaching: Boolean,
    onAttachClick: (() -> Unit)?,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.s),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (onTemplatesClick != null) {
            IconButton(
                onClick = onTemplatesClick,
                modifier = Modifier.size(ACTION_BUTTON_SIZE).testTag("chat_templates"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Quickreply,
                    contentDescription = stringResource(R.string.chat_templates_a11y),
                )
            }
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
        if (onAttachClick != null) {
            IconButton(
                onClick = onAttachClick,
                modifier = Modifier.size(ACTION_BUTTON_SIZE).testTag("chat_attach"),
            ) {
                Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = stringResource(R.string.chat_attach_action),
                )
            }
        }
        if (onScheduleClick != null) {
            IconButton(
                onClick = onScheduleClick,
                modifier = Modifier.size(ACTION_BUTTON_SIZE).testTag("chat_schedule"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ScheduleSend,
                    contentDescription = stringResource(R.string.chat_schedule_action),
                )
            }
        }
        Spacer(modifier = Modifier.width(spacing.s))
        FilledIconButton(
            onClick = onSend,
            enabled = (draft.isNotBlank() || hasAttachments || hasSubject) && !sending && !isAttaching,
            shape = CircleShape,
            modifier = Modifier.size(SEND_BUTTON_SIZE).testTag("chat_send"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.chat_send),
            )
        }
    }
}

/** Необязательная тема MMS над полем ввода; крестик прячет и очищает её. */
@Composable
private fun SubjectField(
    subject: String,
    onSubjectChange: (String) -> Unit,
    onHideSubject: (() -> Unit)?,
) {
    val spacing = LocalSpacing.current
    OutlinedTextField(
        value = subject,
        onValueChange = onSubjectChange,
        placeholder = { Text(stringResource(R.string.chat_mms_subject)) },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        trailingIcon =
            if (onHideSubject != null) {
                {
                    IconButton(
                        onClick = onHideSubject,
                        modifier = Modifier.size(ACTION_BUTTON_SIZE).testTag("chat_subject_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }
            } else {
                null
            },
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("chat_subject"),
    )
}

/** Счётчик SMS под полем ввода: части и остаток символов в последней части. */
@Composable
private fun SmsCounterLine(draft: String) {
    val spacing = LocalSpacing.current
    val segments = remember(draft) { smsSegmentsOf(draft) }
    val unicode = segments.encoding == SmsEncoding.UCS2
    val text =
        stringResource(
            if (unicode) R.string.chat_sms_counter_unicode else R.string.chat_sms_counter,
            segments.parts,
            segments.remainingInLastPart,
        )
    val a11y = stringResource(R.string.chat_sms_counter_a11y, segments.parts, segments.remainingInLastPart)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m)
                .padding(bottom = spacing.xs),
        horizontalArrangement = Arrangement.End,
    ) {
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
}

private const val MAX_INPUT_LINES = 5
private val SEND_BUTTON_SIZE = 52.dp
private val ACTION_BUTTON_SIZE = 40.dp
private val REPLY_ICON_SIZE = 18.dp
