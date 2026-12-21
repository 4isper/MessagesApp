package com.m4isper.messagesapp.presentation.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.timePatternFor
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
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

    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { id -> WidgetConfig.setPinnedThreadId(context, id, threadId = null) }
    }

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
            val language =
                context
                    .withAppLanguage()
                    .resources.configuration.locales[0]
                    .toLanguageTag()
            val preferences = context.getSharedPreferences(LANGUAGE_PREFERENCES_NAME, Context.MODE_PRIVATE)
            if (preferences.getString(KEY_WIDGET_LANGUAGE, null) == language) return
            preferences.edit { putString(KEY_WIDGET_LANGUAGE, language) }
            // В снимке лежат локализованные подписи: композиция подхватит новый язык сразу,
            // не дожидаясь конца 45-секундной Glance-сессии.
            WidgetConversations.snapshot.value?.let { snapshot ->
                WidgetConversations.publish(context, snapshot.active, snapshot.locked)
            }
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
                val localized = context.withAppLanguage()
                val locale = localized.resources.configuration.locales[0]
                widgetStateOf(
                    active = WidgetConversations.load(context),
                    strings = widgetStrings(localized),
                    locale = locale,
                    zone = ZoneId.systemDefault(),
                    timePattern = timePatternFor(locale, DateFormat.is24HourFormat(context)),
                    locked = WidgetConversations.isLocked(context),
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
        provideLiveGlance(context, id)
    }

    /**
     * Живая сессия: композиция читает снимок из [WidgetConversations].
     *
     * Сессия Glance живёт в фоне и перерисовывается по событиям `update()`, но сама
     * подписка на провайдер в фоне приходит с задержкой: система откладывает
     * уведомления ContentObserver для кэшированного процесса. Поэтому свежий список
     * и подписи публикуют приёмники и интерфейс, а композиция лишь следит за снимком.
     */
    private suspend fun provideLiveGlance(
        context: Context,
        id: GlanceId,
    ) {
        val packageName = context.packageName
        val openApp = openAppIntent(packageName)
        val zone = ZoneId.systemDefault()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val pinnedThreadId = WidgetConfig.pinnedThreadId(context, appWidgetId)
        // Начальные данные — до provideContent, как требует Glance.
        WidgetConversations.refresh(context)
        provideContent {
            val snapshot by WidgetConversations.snapshot.collectAsState()
            val current = snapshot
            if (current != null) {
                GlanceTheme {
                    // Канон: на низком виджете шапка отдаёт место списку.
                    val showTitleBar = LocalSize.current.height >= TITLE_BAR_MIN_HEIGHT
                    val timePattern =
                        timePatternFor(current.locale, DateFormat.is24HourFormat(context))
                    MessagesWidgetContent(
                        state =
                            widgetStateOf(
                                active = visibleConversations(current, pinnedThreadId),
                                strings = current.strings,
                                locale = current.locale,
                                zone = zone,
                                timePattern = timePattern,
                                locked = current.locked,
                            ),
                        strings = current.strings,
                        packageName = packageName,
                        openApp = openApp,
                        showTitleBar = showTitleBar,
                    )
                }
            }
        }
    }

    /** Закреплённый диалог показывается один; при замке или без закрепления — обычный список. */
    private fun visibleConversations(
        snapshot: WidgetSnapshot,
        pinnedThreadId: Long?,
    ): List<ConversationSummary> =
        if (!snapshot.locked && pinnedThreadId != null) {
            snapshot.active.filter { conversation -> conversation.threadId == pinnedThreadId }
        } else {
            snapshot.active
        }

    /** Отрисовка без наблюдения: превью в списке виджетов и состояния без данных. */
    private suspend fun renderStatic(
        context: Context,
        state: MessagesWidgetState,
    ) {
        val packageName = context.packageName
        val localized = context.withAppLanguage()
        val strings = widgetStrings(localized)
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

    /** Включён замок приложения: вместо диалогов виджет просит открыть приложение. */
    data object Locked : MessagesWidgetState
}
