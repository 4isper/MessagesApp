package com.m4isper.messagesapp.presentation.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.presentation.common.format.formatMessageDateTime
import com.m4isper.messagesapp.presentation.common.format.rememberTimePattern
import com.m4isper.messagesapp.ui.components.AppBottomSheet
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import java.time.DayOfWeek
import java.time.ZoneId

/** Лист «+»: вложения MMS, тема и быстрые действия над черновиком. */
@Composable
fun AttachmentSheet(
    onPhoto: () -> Unit,
    onCamera: () -> Unit,
    onVoice: () -> Unit,
    onContact: () -> Unit,
    onFile: () -> Unit,
    onSubject: () -> Unit,
    onDismiss: () -> Unit,
    onTemplates: (() -> Unit)? = null,
    onSchedule: (() -> Unit)? = null,
) {
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("attachment_sheet"),
    ) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(
                text = stringResource(R.string.chat_add_action),
                style = MaterialTheme.typography.titleLarge,
            )
            AttachmentSection(title = stringResource(R.string.chat_add_section_attach))
            AttachmentOption(
                label = stringResource(R.string.chat_attach_photo),
                icon = Icons.Filled.Image,
                testTag = "attach_photo",
                onClick = onPhoto,
            )
            AttachmentOption(
                label = stringResource(R.string.chat_attach_camera),
                icon = Icons.Filled.PhotoCamera,
                testTag = "attach_camera",
                onClick = onCamera,
            )
            AttachmentOption(
                label = stringResource(R.string.chat_attach_voice),
                icon = Icons.Filled.Mic,
                testTag = "attach_voice",
                onClick = onVoice,
            )
            AttachmentOption(
                label = stringResource(R.string.chat_attach_contact),
                icon = Icons.Filled.Person,
                testTag = "attach_contact",
                onClick = onContact,
            )
            AttachmentOption(
                label = stringResource(R.string.chat_attach_file),
                icon = Icons.Filled.AttachFile,
                testTag = "attach_file",
                onClick = onFile,
            )
            AttachmentSection(title = stringResource(R.string.chat_add_section_message))
            AttachmentOption(
                label = stringResource(R.string.chat_mms_subject),
                icon = Icons.AutoMirrored.Filled.Subject,
                testTag = "attach_subject",
                onClick = onSubject,
            )
            if (onTemplates != null) {
                AttachmentOption(
                    label = stringResource(R.string.chat_templates_title),
                    icon = Icons.Filled.Quickreply,
                    testTag = "attach_templates",
                    onClick = onTemplates,
                )
            }
            if (onSchedule != null) {
                AttachmentOption(
                    label = stringResource(R.string.chat_schedule_action),
                    icon = Icons.AutoMirrored.Filled.ScheduleSend,
                    testTag = "attach_schedule",
                    onClick = onSchedule,
                )
            }
        }
    }
}

/** Заголовок группы действий внутри листа «+». */
@Composable
private fun AttachmentSection(title: String) {
    val spacing = LocalSpacing.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = spacing.m, bottom = spacing.xs),
    )
}

@Composable
private fun AttachmentOption(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = spacing.m)
                .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.s),
        )
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Лист шаблонов: поиск, фильтр по категориям и вставка фразы в черновик. */
@Composable
fun TemplatesSheet(
    templates: List<MessageTemplate>,
    onPick: (MessageTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val categories = remember(templates) { templates.map { it.category }.filter { it.isNotBlank() }.distinct() }
    val visible = remember(templates, query, selectedCategory) { filterTemplates(templates, query, selectedCategory) }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("templates_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_templates_title),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.templates_search_hint)) },
            singleLine = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.s)
                    .testTag("templates_search"),
        )
        if (categories.isNotEmpty()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = spacing.xs),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(stringResource(R.string.templates_filter_all)) },
                    modifier = Modifier.padding(end = spacing.xs).testTag("template_category_all"),
                )
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        label = { Text(category) },
                        modifier = Modifier.padding(end = spacing.xs).testTag("template_category_$category"),
                    )
                }
            }
        }
        if (visible.isEmpty()) {
            Text(
                text = stringResource(R.string.templates_search_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = spacing.m).testTag("templates_search_empty"),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(top = spacing.s).heightIn(max = SHEET_LIST_MAX_HEIGHT),
            ) {
                items(items = visible, key = { template -> template.id }) { template ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(template) }
                                .padding(vertical = spacing.m)
                                .testTag("template_option"),
                    ) {
                        Text(
                            text = template.text,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (template.category.isNotBlank()) {
                            Text(
                                text = template.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Поиск по тексту и категории плюс фильтр по выбранной категории. */
internal fun filterTemplates(
    templates: List<MessageTemplate>,
    query: String,
    category: String? = null,
): List<MessageTemplate> {
    val needle = query.trim()
    return templates.filter { template ->
        val matchesCategory = category == null || template.category == category
        val matchesQuery =
            needle.isEmpty() ||
                template.text.contains(needle, ignoreCase = true) ||
                template.category.contains(needle, ignoreCase = true)
        matchesCategory && matchesQuery
    }
}

/** Лист выбора времени отложенной отправки: быстрые варианты и произвольные дата/время. */
@Composable
fun ScheduleSheet(
    onPickAt: (Long, RepeatRule, Set<DayOfWeek>) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var pickingDateTime by remember { mutableStateOf(false) }
    var repeat by remember { mutableStateOf(RepeatRule.NONE) }
    var repeatDays by remember { mutableStateOf(emptySet<DayOfWeek>()) }
    val options =
        listOf(
            stringResource(R.string.schedule_in_1h) to HOUR_MS,
            stringResource(R.string.schedule_in_3h) to HOUR_MS * 3,
            stringResource(R.string.schedule_in_1d) to HOUR_MS * 24,
        )
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("schedule_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_schedule_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Column(modifier = Modifier.padding(top = spacing.s)) {
            RepeatPicker(
                repeat = repeat,
                repeatDays = repeatDays,
                baseDateMillis = System.currentTimeMillis(),
                tagPrefix = "schedule_repeat",
                onChange = { rule, days ->
                    repeat = rule
                    repeatDays = days
                },
            )
            options.forEach { (label, delay) ->
                ScheduleOption(
                    label = label,
                    testTag = "schedule_option",
                ) { onPickAt(System.currentTimeMillis() + delay, repeat, repeatDays) }
            }
            ScheduleOption(
                label = stringResource(R.string.schedule_pick_datetime),
                testTag = "schedule_custom",
            ) { pickingDateTime = true }
        }
    }
    if (pickingDateTime) {
        DateTimePickerDialog(
            onPicked = { sendAtMillis ->
                pickingDateTime = false
                onPickAt(sendAtMillis, repeat, repeatDays)
            },
            onDismiss = { pickingDateTime = false },
        )
    }
}

@Composable
private fun ScheduleOption(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = spacing.m)
                .testTag(testTag),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

private val SHEET_LIST_MAX_HEIGHT = 420.dp
private const val HOUR_MS = 60 * 60 * 1000L

/** Лист уведомлений открытого диалога: звук, вибрация, превью, автоответ и беззвучный режим. */
@Composable
fun ChatSoundSheet(
    soundLabel: String,
    hasCustomSound: Boolean,
    vibration: Boolean,
    hidePreview: Boolean,
    autoReply: Boolean,
    autoReplyText: String = "",
    muted: Boolean,
    muteUntilMillis: Long,
    onPickSound: () -> Unit,
    onResetSound: () -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onHidePreviewChange: (Boolean) -> Unit,
    onAutoReplyChange: (Boolean) -> Unit,
    onEditAutoReplyText: () -> Unit = {},
    onMuteOff: () -> Unit,
    onMuteFor: (Long) -> Unit,
    onMuteForever: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    AppBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("chat_sound_sheet"),
    ) {
        Text(
            text = stringResource(R.string.chat_menu_notifications),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickSound)
                    .padding(vertical = spacing.m)
                    .testTag("chat_sound_pick"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = spacing.s),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.chat_sound_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = soundLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (hasCustomSound) {
            TextButton(
                onClick = onResetSound,
                modifier = Modifier.testTag("chat_sound_reset"),
            ) {
                Text(stringResource(R.string.chat_sound_reset))
            }
        }
        ChatSwitchRow(
            icon = Icons.Filled.Vibration,
            label = stringResource(R.string.chat_vibration_title),
            checked = vibration,
            onCheckedChange = onVibrationChange,
            testTag = "chat_vibration_switch",
        )
        ChatSwitchRow(
            icon = Icons.Filled.VisibilityOff,
            label = stringResource(R.string.chat_hide_preview_title),
            checked = hidePreview,
            onCheckedChange = onHidePreviewChange,
            testTag = "chat_hide_preview_switch",
        )
        ChatSwitchRow(
            icon = Icons.Filled.Quickreply,
            label = stringResource(R.string.chat_auto_reply_title),
            checked = autoReply,
            onCheckedChange = onAutoReplyChange,
            testTag = "chat_auto_reply_switch",
        )
        if (autoReply) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onEditAutoReplyText)
                        .padding(vertical = spacing.s)
                        .testTag("chat_auto_reply_text_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Quickreply,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = spacing.s),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.chat_auto_reply_text_title),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text =
                            autoReplyText.ifBlank {
                                stringResource(R.string.chat_auto_reply_text_default)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("chat_auto_reply_text_value"),
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.chat_mute_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = muteStatusLabel(muted = muted, muteUntilMillis = muteUntilMillis),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("chat_mute_status"),
        )
        Column(modifier = Modifier.padding(top = spacing.xs)) {
            MuteOption(label = stringResource(R.string.chat_mute_1h), testTag = "chat_mute_1h") {
                onMuteFor(MUTE_HOUR_MS)
            }
            MuteOption(label = stringResource(R.string.chat_mute_8h), testTag = "chat_mute_8h") {
                onMuteFor(MUTE_8H_MS)
            }
            MuteOption(label = stringResource(R.string.chat_mute_1d), testTag = "chat_mute_1d") {
                onMuteFor(MUTE_DAY_MS)
            }
            MuteOption(label = stringResource(R.string.chat_mute_forever), testTag = "chat_mute_forever") {
                onMuteForever()
            }
            if (muted) {
                MuteOption(label = stringResource(R.string.chat_mute_off), testTag = "chat_mute_off") {
                    onMuteOff()
                }
            }
        }
    }
}

/** Строка листа чата с иконкой, подписью и переключателем. */
@Composable
private fun ChatSwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = spacing.s),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun muteStatusLabel(
    muted: Boolean,
    muteUntilMillis: Long,
): String {
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = rememberTimePattern()
    return when {
        !muted -> stringResource(R.string.chat_mute_on)
        muteUntilMillis <= 0L -> stringResource(R.string.chat_mute_forever)
        else -> {
            val until = formatMessageDateTime(muteUntilMillis, zone, locale, timePattern)
            stringResource(R.string.chat_mute_until, until)
        }
    }
}

@Composable
private fun MuteOption(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = spacing.s)
                .testTag(testTag),
    )
}

private const val MUTE_HOUR_MS = 60L * 60L * 1000L
private const val MUTE_8H_MS = 8L * MUTE_HOUR_MS
private const val MUTE_DAY_MS = 24L * MUTE_HOUR_MS
