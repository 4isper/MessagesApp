package com.m4isper.messagesapp.di

import android.app.Application
import android.content.Context
import com.m4isper.messagesapp.data.contacts.ContactsLookupDataSource
import com.m4isper.messagesapp.data.sms.IncomingSmsHandler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

@DependencyGraph(AppScope::class)
interface AppGraph :
    ViewModelGraph,
    UseCaseProviders {
    /** Точки входа Android: приёмник входящих SMS сохраняет их в провайдер. */
    val incomingSmsHandler: IncomingSmsHandler

    /** Имя контакта для заголовка уведомления о входящем SMS. */
    val contactsLookup: ContactsLookupDataSource

    @Provides
    fun provideContext(application: Application): Context = application.applicationContext

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides application: Application,
        ): AppGraph
    }
}
