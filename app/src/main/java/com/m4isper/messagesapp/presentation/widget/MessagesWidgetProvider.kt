package com.m4isper.messagesapp.presentation.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Виджет на главном экране: последние диалоги и переход в переписку по нажатию.
 * Данные читаются из репозиториев, поэтому виджет работает без запуска интерфейса
 * приложения. Реализован на Jetpack Glance по каноническому layout'у «action list»:
 * заголовок, скроллящийся список строк и пустое состояние.
 */
class MessagesWidgetProvider : WidgetReceiver() {
    override val glanceAppWidget = MessagesGlanceWidget()

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_REFRESH) return
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch {
            try {
                updateWidgets(context, MessagesWidgetProvider::class.java, glanceAppWidget)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Виджет просит обновить данные: например, после входящего SMS или прочтения. */
        const val ACTION_REFRESH = "com.m4isper.messagesapp.action.REFRESH_WIDGET"

        /** Есть ли на экране хотя бы один экземпляр виджета сообщений. */
        fun hasWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MessagesWidgetProvider::class.java)
            return manager.getAppWidgetIds(component).isNotEmpty()
        }

        /** Обновить все экземпляры виджета: вызывается из приложения. */
        fun refresh(context: Context) {
            // Превью в списке виджетов обновляем вместе с данными, но не чаще раза в час.
            WidgetPreviews.publishIfStale(context)
            if (!hasWidgets(context)) return
            // Небольшая пауза: диалог должен успеть сохраниться до перерисовки.
            Handler(Looper.getMainLooper()).postDelayed(
                {
                    context.sendBroadcast(
                        Intent(context, MessagesWidgetProvider::class.java).setAction(ACTION_REFRESH),
                    )
                },
                REFRESH_DELAY_MILLIS,
            )
        }

        /** Пауза перед перерисовкой виджета: ждём записи в провайдер и хранилища. */
        private const val REFRESH_DELAY_MILLIS = 500L

        /**
         * Glance не перерисовывает виджет при смене локали, поэтому заголовок остался бы
         * на прежнем языке до следующего обновления данных. Сверяем язык при старте.
         */
        fun refreshIfLanguageChanged(context: Context) {
            val locales = context.resources.configuration.locales
            val language = locales[0].toLanguageTag()
            val preferences = context.getSharedPreferences(LANGUAGE_PREFERENCES_NAME, Context.MODE_PRIVATE)
            if (preferences.getString(KEY_WIDGET_LANGUAGE, null) == language) return
            preferences.edit { putString(KEY_WIDGET_LANGUAGE, language) }
            refresh(context)
        }

        private const val LANGUAGE_PREFERENCES_NAME = "widget_locale"
        private const val KEY_WIDGET_LANGUAGE = "language"
    }
}

/** Содержимое виджета сообщений: Glance-реализация канонического action list. */
class MessagesGlanceWidget : GlanceAppWidget() {
    // Exact: одна отрисовка под фактический размер, без набора view на каждый брекет.
    override val sizeMode: SizeMode = SizeMode.Exact

    // Превью: две ширины и высота штатного 2×2 — иначе шапка в превью скрылась бы
    // из-за порога 180 dp и картинка не совпадала бы с виджетом на экране.
    override val previewSizeMode: PreviewSizeMode =
        SizeMode.Responsive(
            setOf(DpSize(180.dp, 196.dp), DpSize(360.dp, 196.dp)),
        )

    /** Сгенерированное превью (Android 15+) рисует тот же контент с реальными диалогами. */
    override suspend fun providePreview(
        context: Context,
        widgetCategory: Int,
    ) {
        val state =
            if (!hasReadSmsPermission(context)) {
                MessagesWidgetState.NoPermission
            } else {
                widgetStateOf(
                    active = WidgetConversations.load(context),
                    strings = widgetStrings(context),
                    locale = context.resources.configuration.locales[0],
                    zone = ZoneId.systemDefault(),
                )
            }
        renderStatic(context, state)
    }

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        if (!hasReadSmsPermission(context)) {
            renderStatic(context, MessagesWidgetState.NoPermission)
            return
        }
        provideLiveGlance(context)
    }

    /**
     * Живая сессия: композиция читает снимок из [WidgetConversations].
     *
     * Сессия Glance живёт в фоне и перерисовывается по событиям `update()`, но сама
     * подписка на провайдер в фоне приходит с задержкой: система откладывает
     * уведомления ContentObserver для кэшированного процесса. Поэтому свежий список
     * публикуют приёмники и интерфейс, а композиция лишь следит за снимком.
     */
    private suspend fun provideLiveGlance(context: Context) {
        val packageName = context.packageName
        val strings = widgetStrings(context)
        val openApp = openAppIntent(packageName)
        val locale = context.resources.configuration.locales[0]
        val zone = ZoneId.systemDefault()
        // Начальные данные — до provideContent, как требует Glance.
        WidgetConversations.refresh(context)
        provideContent {
            val active by WidgetConversations.conversations.collectAsState()
            GlanceTheme {
                // Канон: на низком виджете шапка отдаёт место списку.
                val showTitleBar = LocalSize.current.height >= TITLE_BAR_MIN_HEIGHT
                MessagesWidgetContent(
                    state = widgetStateOf(active.orEmpty(), strings, locale, zone),
                    strings = strings,
                    packageName = packageName,
                    openApp = openApp,
                    showTitleBar = showTitleBar,
                )
            }
        }
    }

    /** Отрисовка без наблюдения: превью в списке виджетов и состояния без данных. */
    private suspend fun renderStatic(
        context: Context,
        state: MessagesWidgetState,
    ) {
        val packageName = context.packageName
        val strings = widgetStrings(context)
        val openApp = openAppIntent(packageName)
        provideContent {
            GlanceTheme {
                val showTitleBar = LocalSize.current.height >= TITLE_BAR_MIN_HEIGHT
                MessagesWidgetContent(
                    state = state,
                    strings = strings,
                    packageName = packageName,
                    openApp = openApp,
                    showTitleBar = showTitleBar,
                )
            }
        }
    }

    private fun hasReadSmsPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
}

/** Состояние содержимого виджета: диалоги, пустой список или нет доступа к SMS. */
internal sealed interface MessagesWidgetState {
    data class Content(
        val conversations: List<WidgetConversation>,
    ) : MessagesWidgetState

    data object Empty : MessagesWidgetState

    data object NoPermission : MessagesWidgetState
}
