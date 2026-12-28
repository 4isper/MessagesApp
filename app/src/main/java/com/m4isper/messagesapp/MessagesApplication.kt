package com.m4isper.messagesapp

import android.app.Application
import com.m4isper.messagesapp.di.AppGraph
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import dev.zacsweers.metro.createGraphFactory

class MessagesApplication : Application() {
    val appGraph: AppGraph by lazy {
        createGraphFactory<AppGraph.Factory>().create(this)
    }

    override fun onCreate() {
        super.onCreate()
        IncomingSmsNotifier.ensureChannel(this)
    }
}
