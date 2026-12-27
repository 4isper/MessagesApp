package com.m4isper.messagesapp.presentation.chat.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.chat.formatRecordingElapsed
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/** Панель записи голосовой заметки: заменяет композер на время записи. */
@Composable
internal fun VoiceRecordingBar(
    seconds: Int,
    onStop: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val transition = rememberInfiniteTransition(label = "voice_recording")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = RECORDING_DOT_MIN_ALPHA,
        animationSpec = infiniteRepeatable(tween(RECORDING_PULSE_MS), RepeatMode.Reverse),
        label = "voice_recording_dot",
    )
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier =
                Modifier.windowInsetsPadding(
                    WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom),
                ),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.m, vertical = spacing.s)
                        .testTag("voice_recording_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(RECORDING_DOT_SIZE)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = dotAlpha)),
                )
                Spacer(modifier = Modifier.width(spacing.s))
                Text(
                    text = stringResource(R.string.chat_recording_label, formatRecordingElapsed(seconds)),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    modifier = Modifier.testTag("voice_recording_label"),
                )
                Spacer(modifier = Modifier.width(spacing.s))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(WAVEFORM_BAR_GAP, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WAVEFORM_HEIGHTS.forEach { height ->
                        Box(
                            modifier =
                                Modifier
                                    .size(width = WAVEFORM_BAR_WIDTH, height = height)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = WAVEFORM_BAR_ALPHA),
                                    ),
                        )
                    }
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(RECORDING_BUTTON_SIZE).testTag("voice_recording_cancel"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.chat_recording_cancel),
                    )
                }
                FilledIconButton(
                    onClick = onStop,
                    modifier = Modifier.size(RECORDING_BUTTON_SIZE).testTag("voice_recording_stop"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = stringResource(R.string.chat_recording_stop),
                        modifier = Modifier.size(RECORDING_STOP_ICON_SIZE),
                    )
                }
            }
        }
    }
}

private val RECORDING_DOT_SIZE = 10.dp
private val RECORDING_BUTTON_SIZE = 48.dp
private val RECORDING_STOP_ICON_SIZE = 20.dp
private val WAVEFORM_BAR_WIDTH = 3.dp
private val WAVEFORM_BAR_GAP = 3.dp
private const val RECORDING_DOT_MIN_ALPHA = 0.3f
private const val RECORDING_PULSE_MS = 650
private const val WAVEFORM_BAR_ALPHA = 0.55f
private val WAVEFORM_HEIGHTS = listOf(6.dp, 12.dp, 18.dp, 10.dp, 14.dp, 8.dp)
