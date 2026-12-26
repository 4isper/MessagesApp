package com.m4isper.messagesapp.presentation.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.common.Loadable
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.incoming.VisibleChat
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Ключи сообщений, в тексте которых встречается запрос поиска по переписке. */
internal fun matchMessageKeys(
    messages: List<Message>?,
    query: String,
): List<String> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    return messages
        .orEmpty()
        .filter { message ->
            message.body.contains(needle, ignoreCase = true)
        }.map { it.stableKey }
}

/** Индекс активного совпадения всегда в границах списка, даже если выдача изменилась. */
internal fun safeMatchIndex(
    index: Int,
    matchesCount: Int,
): Int = if (matchesCount == 0) 0 else index.coerceIn(0, matchesCount - 1)

/** Вставляет шаблон быстрого ответа в черновик: заменяет пустой или дописывает к набранному. */
internal fun applyReplyTemplate(
    draft: String,
    template: String,
): String = if (draft.isBlank()) template else draft.trimEnd() + " " + template

/** Подставляет имя контакта в `{name}`; без имени переменная становится пустой строкой. */
internal fun applyTemplateVariables(
    template: String,
    contactName: String,
): String = template.replace("{name}", contactName.trim())

/** В переписке есть непрочитанное входящее: его пора отметить прочитанным. */
internal fun hasUnreadIncoming(content: Loadable<List<Message>>): Boolean =
    content is Loadable.Content && content.data.any { message -> !message.isOutgoing && !message.isRead }

/** Автофокус нужен только новому пустому чату (SENDTO/«Новое сообщение»), и один раз. */
internal fun shouldAutoFocusNewChat(
    threadId: Long?,
    address: String,
    content: Loadable<List<Message>>,
    alreadyRequested: Boolean,
): Boolean {
    if (alreadyRequested || threadId != null || address.isBlank()) return false
    return content == Loadable.Empty
}

/** Копирует текст в буфер; на Android 13+ системное подтверждение уже показывает сама система. */
internal fun copyToClipboard(
    context: Context,
    text: String,
    copiedLabel: String,
) {
    if (text.isBlank()) return
    context
        .getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText(null, text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
    }
}

internal fun shareMessage(
    context: Context,
    body: String,
) {
    if (body.isBlank()) return
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, body)
    ignoreFailure { context.startActivity(Intent.createChooser(send, context.getString(R.string.action_share))) }
}

/**
 * Эффекты присутствия в открытом чате: вход/выход из VisibleChat, снятие
 * уведомления и отметка о прочтении, одноразовый автофокус нового пустого чата.
 */
@Composable
internal fun ChatPresenceEffects(
    threadId: Long?,
    address: String,
    content: Loadable<List<Message>>,
    hasMessages: Boolean,
    onMarkRead: () -> Unit,
    onAutoFocus: () -> Unit,
) {
    val context = LocalContext.current
    var autoFocusRequested by remember { mutableStateOf(false) }
    LifecycleResumeEffect(threadId) {
        if (threadId != null) VisibleChat.enter(threadId)
        onPauseOrDispose { if (threadId != null) VisibleChat.leave(threadId) }
    }
    LaunchedEffect(threadId, hasMessages) {
        if (threadId != null && hasMessages) {
            // Переписка на экране: уведомление по ней больше не нужно.
            IncomingSmsNotifier.cancel(context, threadId)
        }
    }
    val hasUnread = hasUnreadIncoming(content)
    LaunchedEffect(threadId, hasUnread) {
        if (threadId != null && hasUnread) {
            // Входящее пришло в уже открытый чат: оно на экране, снимаем непрочитанность
            // сразу, иначе счётчик в списке чатов останется до повторного открытия.
            IncomingSmsNotifier.cancel(context, threadId)
            onMarkRead()
        }
    }
    LaunchedEffect(threadId) {
        threadId?.let { IncomingSmsNotifier.cancel(context, it) }
    }
    LaunchedEffect(threadId, address, content) {
        if (shouldAutoFocusNewChat(threadId, address, content, autoFocusRequested)) {
            autoFocusRequested = true
            onAutoFocus()
        }
    }
}

/** Разделитель «Непрочитанные» перед первым непрочитанным входящим. */
@Composable
internal fun UnreadDivider(text: String) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.s)
                .testTag("chat_unread_divider"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = spacing.s),
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
    }
}

/** Строка идущей записи голосовой заметки: таймер, отмена и остановка с прикреплением. */
@Composable
internal fun VoiceRecordingRow(
    seconds: Int,
    onStop: () -> Unit,
    onCancel: () -> Unit,
) {
    val spacing = LocalSpacing.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.m, vertical = spacing.xs)
                .testTag("voice_recording_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(RECORDING_DOT_SIZE).clip(CircleShape).background(MaterialTheme.colorScheme.error))
        Spacer(modifier = Modifier.width(spacing.s))
        Text(
            text = stringResource(R.string.chat_recording_label, formatRecordingElapsed(seconds)),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).testTag("voice_recording_label"),
        )
        IconButton(
            onClick = onCancel,
            modifier = Modifier.testTag("voice_recording_cancel"),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.chat_recording_cancel),
            )
        }
        IconButton(
            onClick = onStop,
            modifier = Modifier.testTag("voice_recording_stop"),
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.chat_recording_stop),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private val RECORDING_DOT_SIZE = 10.dp
