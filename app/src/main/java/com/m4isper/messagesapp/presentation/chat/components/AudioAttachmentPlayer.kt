package com.m4isper.messagesapp.presentation.chat.components

import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.model.MmsAttachment
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

/**
 * Проигрыватель голосовой заметки или аудио-вложения MMS: читает часть из
 * системного провайдера через ContentResolver, сеть не используется.
 */
@Composable
internal fun AudioAttachmentPlayer(
    attachment: MmsAttachment,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val player = remember(attachment.partId) { MediaPlayer() }
    var isPrepared by remember(attachment.partId) { mutableStateOf(false) }
    var isPlaying by remember(attachment.partId) { mutableStateOf(false) }
    var durationMillis by remember(attachment.partId) { mutableLongStateOf(0L) }
    var positionMillis by remember(attachment.partId) { mutableLongStateOf(0L) }

    DisposableEffect(player) {
        onDispose { ignoreFailure { player.release() } }
    }
    LaunchedEffect(player, attachment.partId) {
        ignoreFailure {
            player.setDataSource(context, Uri.parse(mmsPartUri(attachment.partId)))
            player.setOnPreparedListener { ready ->
                isPrepared = true
                durationMillis = ready.duration.coerceAtLeast(0).toLong()
            }
            player.setOnCompletionListener { done ->
                isPlaying = false
                positionMillis = 0L
                ignoreFailure { done.seekTo(0) }
            }
            player.prepareAsync()
        }
    }
    LaunchedEffect(isPlaying, player) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            positionMillis = runCatching { player.currentPosition.toLong() }.getOrDefault(positionMillis)
            delay(PROGRESS_POLL_MILLIS)
        }
    }

    val toggleLabel = stringResource(if (isPlaying) R.string.chat_audio_pause else R.string.chat_audio_play)
    val progress = if (durationMillis > 0L) (positionMillis.toFloat() / durationMillis).coerceIn(0f, 1f) else 0f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CORNER))
                .padding(vertical = spacing.xs)
                .testTag("mms_audio_${attachment.partId}"),
    ) {
        IconButton(
            onClick = {
                if (!isPrepared) return@IconButton
                ignoreFailure {
                    if (player.isPlaying) {
                        player.pause()
                        isPlaying = false
                    } else {
                        player.start()
                        isPlaying = true
                    }
                }
            },
            modifier = Modifier.size(BUTTON_SIZE).testTag("mms_audio_toggle_${attachment.partId}"),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = toggleLabel,
                tint = contentColor,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = attachment.fileName.ifBlank { stringResource(R.string.chat_audio_title) },
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(spacing.xs))
            LinearProgressIndicator(
                progress = { progress },
                color = contentColor,
                trackColor = contentColor.copy(alpha = TRACK_ALPHA),
                modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT),
            )
            Text(
                text = "${formatAudioTime(positionMillis)} / ${formatAudioTime(durationMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                modifier = Modifier.padding(top = spacing.xs).testTag("mms_audio_time_${attachment.partId}"),
            )
        }
        Spacer(modifier = Modifier.width(spacing.xs))
    }
}

private const val PROGRESS_POLL_MILLIS = 200L
private const val SECONDS_PER_MINUTE = 60
private val BUTTON_SIZE = 40.dp
private val CORNER = 12.dp
private val PROGRESS_HEIGHT = 4.dp
private const val TRACK_ALPHA = 0.24f

/** Длительность аудио в формате «м:сс»; отрицательные значения — «0:00». */
internal fun formatAudioTime(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L).toInt()
    return "${totalSeconds / SECONDS_PER_MINUTE}:${(totalSeconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
}
