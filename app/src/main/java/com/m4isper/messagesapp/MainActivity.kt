package com.m4isper.messagesapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m4isper.messagesapp.presentation.intent.StartRequest
import com.m4isper.messagesapp.presentation.intent.startActionOf
import com.m4isper.messagesapp.presentation.navigation.MessagesNavHost
import com.m4isper.messagesapp.ui.theme.MessagesAppTheme
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private var requestCounter = 0L
    private val startRequests = MutableStateFlow<StartRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) publishStartAction(intent)
        val vmFactory = (application as MessagesApplication).appGraph.metroViewModelFactory

        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalMetroViewModelFactory provides vmFactory) {
                val startRequest by startRequests.collectAsStateWithLifecycle()
                MessagesAppTheme {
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

    /** Новое действие от системы: показываем его экрану даже если оно повторяет прежнее. */
    private fun publishStartAction(intent: Intent?) {
        requestCounter += 1
        startRequests.value = StartRequest(id = requestCounter, action = startActionOf(intent))
    }
}
