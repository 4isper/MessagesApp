package com.m4isper.messagesapp.presentation.widget

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.intent.ACTION_NEW_MESSAGE
import com.m4isper.messagesapp.presentation.intent.ACTION_OPEN_CHAT

/** Порог из канона: ниже 180 dp шапка отдаёт место списку. */
internal val TITLE_BAR_MIN_HEIGHT = 180.dp

/** Сколько диалогов показывать в виджете: список прокручивается, но не бесконечен. */
internal const val MAX_WIDGET_CONVERSATIONS = 10

/**
 * Строка виджета, подготовленная до композиции: Glance не перестраивает
 * composition при смене конфигурации, поэтому строки и время резолвим заранее.
 */
internal data class WidgetConversation(
    val threadId: Long,
    val address: String,
    val contactId: Long?,
    val title: String,
    val snippet: String,
    val timeText: String,
    val unreadCount: Int,
    val initial: String,
    val hasUnread: Boolean,
)

/** Строки виджета, разрешённые в локали приложения до композиции. */
internal data class WidgetStrings(
    val title: String,
    val empty: String,
    val noPermission: String,
    val noPermissionHint: String,
    val unknown: String,
    val mmsPlaceholder: String,
    val today: String,
    val yesterday: String,
    val lockedTitle: String,
    val lockedHint: String,
    val markRead: String,
    val markAllRead: String,
    val unreadTotal: String,
    val newMessage: String,
)

/** Пустое состояние и состояние без доступа: тап в любом месте открывает приложение. */
@Composable
internal fun WidgetMessage(
    text: String,
    action: Action,
    hint: String? = null,
) {
    Box(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .clickable(action)
                .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
            Text(
                text = text,
                style =
                    TextStyle(
                        fontWeight = FontWeight.Medium,
                        color = GlanceTheme.colors.onSurface,
                        textAlign = TextAlign.Center,
                    ),
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        ),
                )
            }
        }
    }
}

/** Интент строки виджета: открывает диалог в приложении по threadId и данным участника. */
internal fun chatIntent(
    packageName: String,
    conversation: WidgetConversation,
): Intent =
    Intent().apply {
        setClassName(packageName, MainActivity::class.java.name)
        action = ACTION_OPEN_CHAT
        putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, conversation.threadId)
        putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, conversation.address)
        putExtra(IncomingSmsNotifier.EXTRA_TITLE, conversation.title)
        putExtra(IncomingSmsNotifier.EXTRA_CONTACT_ID, conversation.contactId ?: -1L)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

/** Интент действия «Новое сообщение» в шапке виджета: открывает лист нового сообщения. */
internal fun newMessageIntent(packageName: String): Intent =
    Intent().apply {
        setClassName(packageName, MainActivity::class.java.name)
        action = ACTION_NEW_MESSAGE
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

/** Интент «открыть приложение»: шапка виджета и пустые состояния. */
internal fun openAppIntent(packageName: String): Intent =
    Intent().apply {
        setClassName(packageName, MainActivity::class.java.name)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
