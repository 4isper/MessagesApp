package com.m4isper.messagesapp.presentation.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.util.ignoreFailure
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
            val graph = (application as MessagesApplication).appGraph
            val settings by graph.observeSettings().collectAsStateWithLifecycle(initialValue = AppSettings())
            MessagesAppTheme(
                darkTheme = settings.themeMode.isDark(isSystemInDarkTheme()),
                dynamicColor = settings.dynamicColor,
                amoledBlack = settings.amoledBlack,
                accentColor = settings.accentColor,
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
            ignoreFailure {
                val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                MessagesGlanceWidget().update(this@WidgetConfigActivity, manager.getGlanceIdBy(appWidgetId))
            }
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
