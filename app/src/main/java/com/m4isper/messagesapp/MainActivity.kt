package com.m4isper.messagesapp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.presentation.intent.StartRequest
import com.m4isper.messagesapp.presentation.intent.startActionOf
import com.m4isper.messagesapp.presentation.navigation.MessagesNavHost
import com.m4isper.messagesapp.presentation.shortcuts.ConversationShortcuts
import com.m4isper.messagesapp.presentation.widget.MessagesWidgetProvider
import com.m4isper.messagesapp.presentation.widget.WidgetConversations
import com.m4isper.messagesapp.presentation.widget.WidgetPreviews
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var requestCounter = 0L
    private val startRequests = MutableStateFlow<StartRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) publishStartAction(intent)
        syncWidgetsAndShortcuts()
        // Превью виджета для списка виджетов: не чаще раза в час, вне критического пути.
        WidgetPreviews.publishIfStale(this)
        MessagesWidgetProvider.refreshIfLanguageChanged(this)
        val graph = (application as MessagesApplication).appGraph
        val vmFactory = graph.metroViewModelFactory

        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalMetroViewModelFactory provides vmFactory) {
                val startRequest by startRequests.collectAsStateWithLifecycle()
                val settings by graph.observeSettings().collectAsStateWithLifecycle(initialValue = AppSettings())
                val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())
                // Иконки системных панелей следуют выбранной теме, а не только системной.
                LaunchedEffect(darkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                        navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    )
                }
                MessagesAppTheme(
                    darkTheme = darkTheme,
                    dynamicColor = settings.dynamicColor,
                ) {
                    MessagesNavHost(startRequest = startRequest)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        publishStartAction(intent)
    }

    /** Виджет и ярлыки следуют за списком диалогов: входящие, прочтение, архив, блокировка, удаление. */
    private fun syncWidgetsAndShortcuts() {
        val graph = (applicationContext as? MessagesApplication)?.appGraph ?: return
        lifecycleScope.launch {
            graph
                .observeConversationList()
                .distinctUntilChanged()
                .collect { list ->
                    if (!WidgetConversations.publish(list.active)) return@collect
                    ConversationShortcuts.update(applicationContext, list.active)
                    MessagesWidgetProvider.refresh(applicationContext)
                }
        }
    }

    /** Новое действие от системы: показываем его экрану даже если оно повторяет прежнее. */
    private fun publishStartAction(intent: Intent?) {
        requestCounter += 1
        startRequests.value = StartRequest(id = requestCounter, action = startActionOf(intent))
    }
}
