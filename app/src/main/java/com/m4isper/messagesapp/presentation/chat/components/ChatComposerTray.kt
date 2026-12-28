package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.presentation.chat.formatRecordingElapsed
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Контекстная лента над полем ввода: ответ, тема, вложения, отложенные сообщения
 * и подсказки шаблонов в одном горизонтальном ряду. Пока идёт правка темы,
 * над лентой показывается поле темы.
 */
@Composable
internal fun ChatComposerTray(
    replyTo: ReplyPreview?,
    onCancelReply: (() -> Unit)?,
    attachments: List<MmsAttachmentDraft>,
    onRemoveAttachment: (Int) -> Unit,
    subject: String,
    subjectEditing: Boolean,
    onSubjectChange: (String) -> Unit,
    onSubjectEditingDone: () -> Unit,
    onSubjectChipClick: () -> Unit,
    onHideSubject: (() -> Unit)?,
    subjectFocusRequester: FocusRequester?,
    scheduled: List<ScheduledMessage>,
    onCancelScheduled: (String) -> Unit,
    suggestions: List<MessageTemplate>,
    onSuggestion: (MessageTemplate) -> Unit,
    isAttaching: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val subjectChip = !subjectEditing && subject.isNotBlank()
    val hasChips =
        replyTo != null ||
            subjectChip ||
            attachments.isNotEmpty() ||
            isAttaching ||
            scheduled.isNotEmpty() ||
            suggestions.isNotEmpty()
    Column(modifier = modifier.fillMaxWidth().testTag("chat_context_tray")) {
        if (subjectEditing) {
            SubjectEditField(
                subject = subject,
                onSubjectChange = onSubjectChange,
                onHideSubject = onHideSubject,
                onDone = onSubjectEditingDone,
                focusRequester = subjectFocusRequester,
            )
        }
        if (hasChips) {
            TrayChipRow(
                replyTo = replyTo,
                onCancelReply = onCancelReply,
                attachments = attachments,
                onRemoveAttachment = onRemoveAttachment,
                subject = subject,
                subjectChip = subjectChip,
                onSubjectChipClick = onSubjectChipClick,
                onHideSubject = onHideSubject,
                scheduled = scheduled,
                onCancelScheduled = onCancelScheduled,
                suggestions = suggestions,
                onSuggestion = onSuggestion,
                isAttaching = isAttaching,
            )
        }
    }
}

/** Горизонтальный ряд чипов контекста; лишние уходят в прокрутку. */
@Composable
private fun TrayChipRow(
    replyTo: ReplyPreview?,
    onCancelReply: (() -> Unit)?,
    attachments: List<MmsAttachmentDraft>,
    onRemoveAttachment: (Int) -> Unit,
    subject: String,
    subjectChip: Boolean,
    onSubjectChipClick: () -> Unit,
    onHideSubject: (() -> Unit)?,
    scheduled: List<ScheduledMessage>,
    onCancelScheduled: (String) -> Unit,
    suggestions: List<MessageTemplate>,
    onSuggestion: (MessageTemplate) -> Unit,
    isAttaching: Boolean,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.m)
                .padding(top = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (replyTo != null) {
            ReplyChip(replyTo = replyTo, onCancel = onCancelReply)
        }
        if (subjectChip) {
            SubjectChip(subject = subject, onEdit = onSubjectChipClick, onRemove = onHideSubject)
        }
        if (isAttaching) {
            AttachmentLoadingChip()
        }
        attachments.forEachIndexed { index, attachment ->
            AttachmentChip(attachment = attachment, index = index, onRemove = { onRemoveAttachment(index) })
        }
        scheduled.forEach { item ->
            ScheduledChip(item = item, onCancel = { onCancelScheduled(item.id) })
        }
        suggestions.forEachIndexed { index, template ->
            AssistChip(
                onClick = { onSuggestion(template) },
                label = {
                    Text(
                        text = template.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = SUGGESTION_MAX_WIDTH),
                    )
                },
                modifier = Modifier.testTag("template_suggestion_$index"),
            )
        }
    }
}

/** Поле темы MMS над лентой: появляется только на время правки. */
@Composable
private fun SubjectEditField(
    subject: String,
    onSubjectChange: (String) -> Unit,
    onHideSubject: (() -> Unit)?,
    onDone: () -> Unit,
    focusRequester: FocusRequester?,
) {
    val spacing = LocalSpacing.current
    val focusManager = LocalFocusManager.current
    var hadFocus by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = subject,
        onValueChange = onSubjectChange,
        label = { Text(stringResource(R.string.chat_mms_subject)) },
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        trailingIcon =
            if (onHideSubject != null) {
                {
                    IconButton(
                        onClick = onHideSubject,
                        modifier = Modifier.size(SUBJECT_CLOSE_SIZE).testTag("chat_subject_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.chat_subject_hide),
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
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        hadFocus = true
                    } else if (hadFocus) {
                        hadFocus = false
                        onDone()
                    }
                }.testTag("chat_subject"),
    )
}

/** Основа чипа ленты: капсула 44dp с ведущей иконкой и кнопкой удаления. */
@Composable
private fun TrayChip(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val spacing = LocalSpacing.current
    val clickModifier =
        if (onClick != null) {
            Modifier.clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        }
    Surface(
        modifier = modifier.heightIn(min = CHIP_HEIGHT).clip(CircleShape).then(clickModifier),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.heightIn(min = CHIP_HEIGHT).padding(start = spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Чип ответа: автор и начало цитаты. */
@Composable
private fun ReplyChip(
    replyTo: ReplyPreview,
    onCancel: (() -> Unit)?,
) {
    val spacing = LocalSpacing.current
    TrayChip {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Reply,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(CHIP_ICON_SIZE),
        )
        Text(
            text = "${replyTo.sender}: ${replyTo.text}",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .padding(start = spacing.xs)
                    .widthIn(max = REPLY_CHIP_TEXT_MAX_WIDTH)
                    .testTag("chat_reply_preview"),
        )
        if (onCancel != null) {
            ChipRemoveButton(
                onClick = onCancel,
                contentDescription = stringResource(R.string.chat_reply_cancel),
                testTag = "chat_reply_cancel",
            )
        } else {
            Spacer(modifier = Modifier.width(spacing.s))
        }
    }
}

/** Чип темы MMS: тап раскрывает поле темы, крестик скрывает её. */
@Composable
private fun SubjectChip(
    subject: String,
    onEdit: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    val spacing = LocalSpacing.current
    TrayChip(onClick = onEdit, modifier = Modifier.testTag("chat_subject_chip")) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Subject,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CHIP_ICON_SIZE),
        )
        Text(
            text = stringResource(R.string.chat_subject_chip, subject),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = spacing.xs).widthIn(max = SUBJECT_CHIP_TEXT_MAX_WIDTH),
        )
        if (onRemove != null) {
            ChipRemoveButton(
                onClick = onRemove,
                contentDescription = stringResource(R.string.chat_subject_hide),
                testTag = "chat_subject_close",
            )
        } else {
            Spacer(modifier = Modifier.width(spacing.s))
        }
    }
}

/** Чип подготовки вложения: спиннер и подпись, пока файл читается. */
@Composable
private fun AttachmentLoadingChip() {
    val spacing = LocalSpacing.current
    TrayChip(modifier = Modifier.testTag("draft_attachment_loading")) {
        CircularProgressIndicator(
            strokeWidth = LOADING_PROGRESS_STROKE,
            modifier = Modifier.size(LOADING_PROGRESS_SIZE),
        )
        Text(
            text = stringResource(R.string.chat_attach_loading),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(start = spacing.xs),
        )
        Spacer(modifier = Modifier.width(spacing.s))
    }
}

/** Чип вложения: превью картинки или иконка типа, имя и удаление. */
@Composable
private fun AttachmentChip(
    attachment: MmsAttachmentDraft,
    index: Int,
    onRemove: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val name = attachment.fileName.ifBlank { attachment.contentType }
    val isVoice = attachment.durationSeconds != null && attachment.contentType.startsWith("audio/")
    val voiceLabel =
        if (isVoice) {
            stringResource(
                R.string.chat_voice_chip,
                formatRecordingElapsed(attachment.durationSeconds ?: 0),
            )
        } else {
            null
        }
    val displayName = voiceLabel ?: name
    val thumbnail = if (attachment.isImage) remember(attachment.data) { thumbnailOf(attachment.data) } else null
    TrayChip(modifier = Modifier.testTag("draft_attachment_$index")) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(ATTACHMENT_THUMB_SIZE)
                        .clip(RoundedCornerShape(ATTACHMENT_THUMB_CORNER)),
            )
        } else {
            Icon(
                imageVector = if (isVoice) Icons.Filled.Mic else Icons.Filled.AttachFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(CHIP_ICON_SIZE),
            )
        }
        Text(
            text = displayName,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = spacing.xs).widthIn(max = ATTACHMENT_NAME_MAX_WIDTH),
        )
        ChipRemoveButton(
            onClick = onRemove,
            contentDescription = stringResource(R.string.chat_attach_remove_named, displayName),
            testTag = "draft_attachment_remove_$index",
        )
    }
}

/** Чип отложенного сообщения: время с датой (если не сегодня), повтор, превью и отмена. */
@Composable
private fun ScheduledChip(
    item: ScheduledMessage,
    onCancel: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    val timeLabel =
        remember(item.sendAtMillis, timePattern) {
            scheduledChipTime(item.sendAtMillis, System.currentTimeMillis(), zone, locale, timePattern)
        }
    val preview =
        item.body.ifBlank {
            item.subject.ifBlank { stringResource(R.string.chat_mms_placeholder) }
        }
    TrayChip {
        Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CHIP_ICON_SIZE),
        )
        if (item.repeat != RepeatRule.NONE) {
            Icon(
                imageVector = Icons.Filled.Repeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = spacing.xs).size(REPEAT_ICON_SIZE),
            )
        }
        Text(
            text = "$timeLabel · $preview",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = spacing.xs).widthIn(max = SCHEDULED_CHIP_TEXT_MAX_WIDTH),
        )
        ChipRemoveButton(
            onClick = onCancel,
            contentDescription = stringResource(R.string.scheduled_cancel_at, timeLabel),
            testTag = "scheduled_cancel",
        )
    }
}

/** Крестик удаления чипа: визуально компактный, тач-зона 44dp. */
@Composable
private fun ChipRemoveButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
) {
    Box(
        modifier =
            Modifier
                .size(CHIP_REMOVE_SIZE)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = contentDescription,
            modifier = Modifier.size(CHIP_REMOVE_ICON_SIZE),
        )
    }
}

/** Время отложенного сообщения: сегодня — только время, иначе дата и время. */
internal fun scheduledChipTime(
    sendAtMillis: Long,
    nowMillis: Long,
    zone: ZoneId,
    locale: Locale,
    timePattern: String,
): String {
    val at = Instant.ofEpochMilli(sendAtMillis).atZone(zone)
    val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val time = at.format(DateTimeFormatter.ofPattern(timePattern, locale))
    return if (at.toLocalDate() == now.toLocalDate()) {
        time
    } else {
        at.format(DateTimeFormatter.ofPattern("d MMM, $timePattern", locale))
    }
}

private val CHIP_HEIGHT = 44.dp
private val CHIP_REMOVE_SIZE = 44.dp
private val CHIP_ICON_SIZE = 16.dp
private val CHIP_REMOVE_ICON_SIZE = 16.dp
private val REPEAT_ICON_SIZE = 14.dp
private val ATTACHMENT_THUMB_SIZE = 28.dp
private val ATTACHMENT_THUMB_CORNER = 8.dp
private val SUBJECT_CLOSE_SIZE = 40.dp
private val REPLY_CHIP_TEXT_MAX_WIDTH = 220.dp
private val SUBJECT_CHIP_TEXT_MAX_WIDTH = 180.dp
private val ATTACHMENT_NAME_MAX_WIDTH = 140.dp
private val SCHEDULED_CHIP_TEXT_MAX_WIDTH = 200.dp
private val SUGGESTION_MAX_WIDTH = 220.dp
private val LOADING_PROGRESS_SIZE = 16.dp
private val LOADING_PROGRESS_STROKE = 2.dp
