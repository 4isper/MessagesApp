package com.m4isper.messagesapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.Window
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.m4isper.messagesapp.di.AppGraph
import com.m4isper.messagesapp.domain.model.AppSecurity
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.util.ignoreFailure
import com.m4isper.messagesapp.presentation.backup.AutoBackupAlarmScheduler
import com.m4isper.messagesapp.presentation.backup.AutoBackupNotifier
import com.m4isper.messagesapp.presentation.chat.ScheduledSendAlarmScheduler
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.intent.StartRequest
import com.m4isper.messagesapp.presentation.intent.startActionOf
import com.m4isper.messagesapp.presentation.navigation.MessagesNavHost
import com.m4isper.messagesapp.presentation.retention.RetentionAlarmScheduler
import com.m4isper.messagesapp.presentation.scheduled.ScheduledAttachmentFiles
import com.m4isper.messagesapp.presentation.security.AppLockScreen
import com.m4isper.messagesapp.presentation.security.LockOnBackground
import com.m4isper.messagesapp.presentation.security.SecureWindowEffect
import com.m4isper.messagesapp.presentation.settings.LocaleManagerSystemAppLanguage
import com.m4isper.messagesapp.presentation.settings.SharedPrefsAppLanguageStore
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
import com.m4isper.messagesapp.presentation.shortcuts.ConversationShortcuts
import com.m4isper.messagesapp.presentation.widget.MessagesWidgetProvider
import com.m4isper.messagesapp.presentation.widget.WidgetConversations
import com.m4isper.messagesapp.presentation.widget.WidgetPreviews
import com.m4isper.messagesapp.ui.components.KeyShortcutDispatcher
import com.m4isper.messagesapp.ui.components.LocalKeyShortcutDispatcher
import com.m4isper.messagesapp.ui.components.LocalSwipeActions
import com.m4isper.messagesapp.ui.components.SwipeActions
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var requestCounter = 0L
    private val startRequests = MutableStateFlow<StartRequest?>(null)
    private val shortcutDispatcher = KeyShortcutDispatcher()

    // Пока показан замок или настройки защиты ещё не прочитаны, горячие клавиши экранам не отдаём.
    private var shortcutsLocked = true

    override fun attachBaseContext(newBase: Context) {
        // Язык может меняться и с системной страницы «Язык приложения» (Android 13+):
        // хранилище синхронизируем до выбора локали, иначе fallback возьмёт устаревшее.
        syncStoredAppLanguage(newBase)
        super.attachBaseContext(newBase.withAppLanguage())
    }

    /** Держит хранилище языка равным системному выбору, чтобы fallback после «языка системы» не воскресил старый. */
    private fun syncStoredAppLanguage(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val store = SharedPrefsAppLanguageStore(context)
        val system = LocaleManagerSystemAppLanguage(context).current()
        if (system != store.language) store.language = system
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Аппаратные сочетания клавиш (планшеты, DeX) перехватываем на уровне колбэка окна:
        // это раньше фокуса Compose, но не требует переопределять dispatchKeyEvent
        // из ограниченного ComponentActivity. Диалоги и листы — отдельные окна.
        window.callback?.let { original ->
            window.callback = ShortcutWindowCallback(original, shortcutDispatcher) { shortcutsLocked }
        }
        if (savedInstanceState == null) {
            handleCopyCode(this, intent)
            publishStartAction(intent)
        }
        syncWidgetsAndShortcuts()
        syncLanguageSetting()
        restoreScheduledAlarms()
        lifecycleScope.launch {
            val settings =
                runCatching {
                    (application as MessagesApplication)
                        .appGraph
                        .observeSettings()
                        .first()
                }.getOrNull()
            AutoBackupAlarmScheduler.schedule(applicationContext, settings?.autoBackupIntervalDays ?: 0)
            if (settings != null) AutoBackupNotifier.sync(applicationContext, settings)
        }
        RetentionAlarmScheduler.schedule(this)
        lifecycleScope.launch(Dispatchers.IO) {
            val graph = (application as MessagesApplication).appGraph
            ignoreFailure { graph.retentionCleaner.clean() }
            ignoreFailure { graph.pruneOrphanChatData() }
            ignoreFailure { pruneScheduledAttachmentFiles(graph, application) }
        }
        // Превью виджета для списка виджетов: не чаще раза в час, вне критического пути.
        WidgetPreviews.publishIfStale(this)
        MessagesWidgetProvider.refreshIfLanguageChanged(this)
        val graph = (application as MessagesApplication).appGraph

        enableEdgeToEdge()
        setContent {
            MainContent(graph = graph)
        }
    }

    @Composable
    private fun MainContent(graph: AppGraph) {
        val vmFactory = graph.metroViewModelFactory
        CompositionLocalProvider(
            LocalMetroViewModelFactory provides vmFactory,
            LocalKeyShortcutDispatcher provides shortcutDispatcher,
        ) {
            val startRequest by startRequests.collectAsStateWithLifecycle()
            val settings by graph.observeSettings().collectAsStateWithLifecycle(initialValue = AppSettings())
            val security by graph.observeSecurity().collectAsStateWithLifecycle(initialValue = null as AppSecurity?)
            val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())
            // Иконки системных панелей следуют выбранной теме, а не только системной.
            LaunchedEffect(darkTheme) { applySystemBarStyle(darkTheme) }
            MessagesAppTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor,
                amoledBlack = settings.amoledBlack,
                accentColor = settings.accentColor,
            ) {
                val currentSecurity = security
                if (currentSecurity == null) {
                    SideEffect { shortcutsLocked = true }
                    // Ждём настройки защиты, чтобы не мигнуть содержимым до замка.
                    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
                } else {
                    SecureWindowEffect(currentSecurity.secureWindow)
                    var unlocked by remember { mutableStateOf(false) }
                    LockOnBackground(
                        enabled = currentSecurity.appLockEnabled,
                        timeoutSeconds = currentSecurity.lockTimeoutSeconds,
                        onLock = {
                            unlocked = false
                            // Приложение снова под замком — закрытые чаты опять спрашивают PIN.
                            graph.chatLockSession.clear()
                        },
                    )
                    CompositionLocalProvider(
                        LocalSwipeActions provides
                            SwipeActions(
                                start = settings.swipeStartAction,
                                end = settings.swipeEndAction,
                            ),
                    ) {
                        val locked = currentSecurity.appLockEnabled && !unlocked
                        SideEffect { shortcutsLocked = locked }
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Навигация остаётся в композиции под замком: возврат из SAF-пикеров
                            // (экспорт, импорт, папка автобэкапа) не теряет экран и не отменяет
                            // начатую запись, а запросы извне ждут разблокировки.
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .then(if (locked) Modifier.clearAndSetSemantics {} else Modifier),
                            ) {
                                MessagesNavHost(
                                    startRequest = if (locked) null else startRequest,
                                    onRestartRequired = { recreate() },
                                )
                            }
                            if (locked) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent().changes.forEach { it.consume() }
                                                    }
                                                }
                                            },
                                ) {
                                    AppLockScreen(
                                        pinHash = currentSecurity.pinHash,
                                        onUnlocked = { unlocked = true },
                                        biometricsEnabled = currentSecurity.appLockBiometrics,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Иконки статус-бара и навигации — светлые на тёмной теме и тёмные на светлой. */
    private fun applySystemBarStyle(darkTheme: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCopyCode(this, intent)
        publishStartAction(intent)
    }

    /** Виджет и ярлыки следуют за списком диалогов: входящие, прочтение, архив, блокировка, удаление. */
    private fun syncWidgetsAndShortcuts() {
        val graph = (applicationContext as? MessagesApplication)?.appGraph ?: return
        lifecycleScope.launch {
            // В фоне не держим наблюдатель за провайдером: виджет обновляют приёмники
            // и JobScheduler, а при возврате в приложение список догоняет сам.
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    graph.observeConversationList(),
                    graph.observeSecurity(),
                ) { list, security -> list.active to security.appLockEnabled }
                    .distinctUntilChanged()
                    .collect { (active, locked) ->
                        withContext(Dispatchers.Default) {
                            WidgetConversations.publish(applicationContext, active, locked)
                            ConversationShortcuts.update(applicationContext, active, enabled = !locked)
                            MessagesWidgetProvider.refresh(applicationContext)
                        }
                    }
            }
        }
    }

    /** Настройки показывают выбранный язык: после смены с системной страницы актуализируем настройку. */
    private fun syncLanguageSetting() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val graph = (applicationContext as? MessagesApplication)?.appGraph ?: return
        lifecycleScope.launch {
            val system = LocaleManagerSystemAppLanguage(applicationContext).current()
            val settings = graph.observeSettings().first()
            if (settings.appLanguage != system) graph.setAppLanguage(system)
        }
    }

    /** Принудительная остановка снимает будильники: при запуске восстанавливаем их снова. */
    private fun restoreScheduledAlarms() {
        val graph = (applicationContext as? MessagesApplication)?.appGraph ?: return
        lifecycleScope.launch {
            val messages = runCatching { graph.observeScheduledMessages().first() }.getOrDefault(emptyList())
            val scheduler = ScheduledSendAlarmScheduler(applicationContext)
            messages.forEach(scheduler::schedule)
        }
    }

    /** Новое действие от системы: показываем его экрану даже если оно повторяет прежнее. */
    private fun publishStartAction(intent: Intent?) {
        requestCounter += 1
        startRequests.value = StartRequest(id = requestCounter, action = startActionOf(intent))
    }
}

/**
 * Прослойка колбэка окна: отдаёт аппаратные клавиши реестру горячих клавиш
 * до фокуса Compose, а всё остальное (и всё под замком) — исходному колбэку.
 */
private class ShortcutWindowCallback(
    private val delegate: Window.Callback,
    private val dispatcher: KeyShortcutDispatcher,
    private val shortcutsLocked: () -> Boolean,
) : Window.Callback by delegate {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        if (!shortcutsLocked() && dispatcher.dispatch(event)) true else delegate.dispatchKeyEvent(event)
}

/** Действие «Скопировать код» из уведомления: буфер доступен только активной активити. */
private fun handleCopyCode(
    context: Context,
    intent: Intent?,
) {
    val code = intent?.getStringExtra(IncomingSmsNotifier.EXTRA_COPY_CODE)?.takeIf { it.isNotBlank() } ?: return
    intent.removeExtra(IncomingSmsNotifier.EXTRA_COPY_CODE)
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, code))
    Toast.makeText(context, R.string.chat_copied, Toast.LENGTH_SHORT).show()
}

/** Удаляет файлы вложений отложенных MMS, на которые больше не ссылается расписание. */
private suspend fun pruneScheduledAttachmentFiles(
    graph: AppGraph,
    context: Context,
) {
    val active =
        graph.observeScheduledMessages().first().associate { message ->
            message.id to message.attachments.map { attachment -> attachment.filePath }.toSet()
        }
    ScheduledAttachmentFiles(context).pruneOrphans(active)
}
