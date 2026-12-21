package com.m4isper.messagesapp.presentation.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.presentation.shortcuts.ConversationShortcuts

/** Все виджеты приложения: один список и для перерисовки, и для учёта экземпляров. */
internal val WIDGET_PROVIDERS: List<Class<out AppWidgetProvider>> =
    listOf(MessagesWidgetProvider::class.java)

/**
 * Свежий список диалогов — виджету и ярлыкам. Вызывается после входящих SMS и
 * действий из уведомлений, когда данные уже прочитаны из репозитория.
 */
internal suspend fun refreshWidgetsAndShortcuts(application: MessagesApplication) {
    val active = WidgetConversations.refresh(application)
    ConversationShortcuts.update(application, active, enabled = !WidgetConversations.isLocked(application))
    MessagesWidgetProvider.refresh(application)
}

/**
 * То же в корутине вызывающего: служба обновления держит задачу до конца работы,
 * поэтому перерисовка обязана закончиться до [android.app.job.JobService.jobFinished].
 */
internal suspend fun updateAllWidgets(context: Context) {
    updateWidgets(context, MessagesWidgetProvider::class.java, MessagesGlanceWidget())
}

/**
 * Перерисовывает экземпляры одного виджета.
 *
 * Не через `updateAll()`: он ищет экземпляры по имени класса виджета в своём
 * хранилище, а после минфикации имя меняется от сборки к сборке, и в хранилище
 * остаются чужие записи — тогда один виджет рисуется на месте другого. ComponentName
 * приёмника берётся из манифеста и не меняется, поэтому id всегда свои.
 */
internal suspend fun updateWidgets(
    context: Context,
    provider: Class<out AppWidgetProvider>,
    widget: GlanceAppWidget,
) {
    val app = context.applicationContext
    val manager = GlanceAppWidgetManager(app)
    AppWidgetManager
        .getInstance(app)
        .getAppWidgetIds(ComponentName(app, provider))
        .forEach { appWidgetId -> widget.update(app, manager.getGlanceIdBy(appWidgetId)) }
}

/** Есть ли на экране хотя бы один экземпляр нашего виджета. */
internal fun anyWidgetsPinned(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    return WIDGET_PROVIDERS.any { provider ->
        manager.getAppWidgetIds(ComponentName(context, provider)).isNotEmpty()
    }
}
