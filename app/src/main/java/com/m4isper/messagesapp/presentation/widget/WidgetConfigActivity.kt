package com.m4isper.messagesapp.presentation.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import kotlinx.coroutines.launch

/**
 * Конфигурация виджета при добавлении на экран (и при перенастройке):
 * пользователь выбирает «Последние диалоги» или один закреплённый чат.
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLanguage())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId =
            intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED)
        setContent {
            MessagesAppTheme(
                darkTheme = isSystemInDarkTheme(),
                dynamicColor = true,
            ) {
                WidgetConfigScreen(onDone = { threadId -> applyConfig(appWidgetId, threadId) })
            }
        }
    }

    private fun applyConfig(
        appWidgetId: Int,
        threadId: Long?,
    ) {
        WidgetConfig.setPinnedThreadId(this, appWidgetId, threadId)
        lifecycleScope.launch {
            runCatching {
                val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                MessagesGlanceWidget().update(this@WidgetConfigActivity, manager.getGlanceIdBy(appWidgetId))
            }
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
