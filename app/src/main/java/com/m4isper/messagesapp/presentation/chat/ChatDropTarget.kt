package com.m4isper.messagesapp.presentation.chat

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.mms.MmsLimits
import com.m4isper.messagesapp.ui.theme.LocalSpacing

/**
 * Перетаскивание файлов в чат: цель принимает только URI-вложения (из «Файлов»,
 * галереи или другого приложения в разделённом экране), обычный текст не перехватывает.
 */
internal fun canAcceptDrop(mimeTypes: Set<String>): Boolean =
    mimeTypes.any { type ->
        type == ClipDescription.MIMETYPE_TEXT_URILIST || type == "*/*" || !type.startsWith("text/")
    }

/** URI вложений из ClipData перетаскивания; текст, пустые элементы и дубликаты отбрасываются. */
internal fun attachmentUrisFrom(clipData: ClipData?): List<String> {
    if (clipData == null) return emptyList()
    val uris = mutableListOf<String>()
    for (index in 0 until clipData.itemCount) {
        val uri =
            clipData
                .getItemAt(index)
                .uri
                ?.toString()
                ?.takeIf { it.isNotBlank() } ?: continue
        if (uri !in uris) uris += uri
    }
    return uris.take(MmsLimits.MAX_ATTACHMENTS)
}

/** Состояние цели перетаскивания: подсветка при наведении и передача URI в черновик. */
@Stable
internal class AttachmentDropTargetState(
    private val onDrop: (List<String>) -> Unit,
) : DragAndDropTarget {
    var isActive by mutableStateOf(false)
        private set

    override fun onEntered(event: DragAndDropEvent) {
        setActive(true)
    }

    override fun onExited(event: DragAndDropEvent) {
        setActive(false)
    }

    override fun onEnded(event: DragAndDropEvent) {
        setActive(false)
    }

    override fun onDrop(event: DragAndDropEvent): Boolean = handleDrop(event.toAndroidDragEvent().clipData)

    /** Возвращает true, если в перетаскивании были URI и они переданы в черновик. */
    internal fun handleDrop(clipData: ClipData?): Boolean {
        setActive(false)
        val uris = attachmentUrisFrom(clipData)
        if (uris.isEmpty()) return false
        onDrop(uris)
        return true
    }

    internal fun setActive(active: Boolean) {
        isActive = active
    }
}

internal fun Modifier.chatDropTarget(state: AttachmentDropTargetState): Modifier =
    dragAndDropTarget(
        shouldStartDragAndDrop = { event -> canAcceptDrop(event.mimeTypes()) },
        target = state,
    )

/** Подсветка экрана чата, пока пользователь держит файлы над областью перетаскивания. */
@Composable
internal fun ChatDropOverlay(modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    Surface(
        modifier = modifier.testTag("chat_drop_overlay"),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = DROP_OVERLAY_ALPHA),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.AttachFile,
                contentDescription = null,
                modifier = Modifier.size(DROP_ICON_SIZE),
            )
            Spacer(modifier = Modifier.height(spacing.s))
            Text(
                text = stringResource(R.string.chat_drop_attachments),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val DROP_OVERLAY_ALPHA = 0.94f
private val DROP_ICON_SIZE = 48.dp
