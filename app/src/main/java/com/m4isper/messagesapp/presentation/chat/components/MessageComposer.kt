package com.m4isper.messagesapp.presentation.chat.components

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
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
) {
    val spacing = LocalSpacing.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier =
                Modifier
                    .windowInsetsPadding(
                        WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom),
                    ).padding(horizontal = spacing.m, vertical = spacing.s),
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
            if (onScheduleClick != null) {
                IconButton(
                    onClick = onScheduleClick,
                    modifier = Modifier.size(ACTION_BUTTON_SIZE).testTag("chat_schedule"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScheduleSend,
                        contentDescription = stringResource(R.string.chat_schedule_action),
                    )
                }
            }
            Spacer(modifier = Modifier.width(spacing.s))
            FilledIconButton(
                onClick = onSend,
                enabled = draft.isNotBlank() && !sending,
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
}

private const val MAX_INPUT_LINES = 5
private val SEND_BUTTON_SIZE = 52.dp
private val ACTION_BUTTON_SIZE = 40.dp
