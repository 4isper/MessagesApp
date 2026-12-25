package com.m4isper.messagesapp.presentation.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.m4isper.messagesapp.MessagesApplication

/** Параметры действия «Прочитано» на строке виджета. */
internal object MarkReadParams {
    val threadId = ActionParameters.Key<Long>("mark_read_thread_id")
}

/** Нажатие на галочку в виджете: помечает диалог прочитанным и перерисовывает виджет. */
internal class MarkReadActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val threadId = parameters[MarkReadParams.threadId] ?: return
        val application = context.applicationContext as? MessagesApplication ?: return
        application.appGraph.markConversationRead(threadId)
        refreshWidgetsAndShortcuts(application)
    }
}

/** Нажатие «Прочитать все» в шапке виджета: помечает все непрочитанные диалоги прочитанными. */
internal class MarkAllReadActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val application = context.applicationContext as? MessagesApplication ?: return
        val unread = WidgetConversations.load(application).filter { conversation -> conversation.hasUnread }
        unread.forEach { conversation -> application.appGraph.markConversationRead(conversation.threadId) }
        refreshWidgetsAndShortcuts(application)
    }
}
