package com.m4isper.messagesapp.presentation.widget

import android.content.Context
import androidx.core.content.edit

/** Какие диалоги показывает конкретный экземпляр виджета: все свежие или один закреплённый. */
internal object WidgetConfig {
    private const val PREFS_NAME = "widget_config"
    private const val KEY_PREFIX = "pinned_thread_"
    private const val NO_PIN = -1L

    fun pinnedThreadId(
        context: Context,
        appWidgetId: Int,
    ): Long? = prefs(context).getLong(KEY_PREFIX + appWidgetId, NO_PIN).takeIf { it > 0 }

    fun setPinnedThreadId(
        context: Context,
        appWidgetId: Int,
        threadId: Long?,
    ) {
        prefs(context).edit {
            if (threadId == null) {
                remove(KEY_PREFIX + appWidgetId)
            } else {
                putLong(KEY_PREFIX + appWidgetId, threadId)
            }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
