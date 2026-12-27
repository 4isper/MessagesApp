package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SimChoiceStore
import com.m4isper.messagesapp.domain.repository.SimRepository
import com.m4isper.messagesapp.domain.usecase.LoadSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSimsUseCase
import com.m4isper.messagesapp.domain.usecase.LoadSystemDefaultSimUseCase
import com.m4isper.messagesapp.domain.usecase.SaveSimChoiceUseCase
import com.m4isper.messagesapp.domain.usecase.SetSimNotificationUseCase
import dev.zacsweers.metro.Provides

// Use cases выбора SIM: отдельный интерфейс, чтобы не превышать лимит функций
// на интерфейс в detekt. Собираются так же — composition root'ом.
interface SimUseCaseProviders {
    @Provides
    fun provideLoadSimsUseCase(repository: SimRepository): LoadSimsUseCase = LoadSimsUseCase(repository)

    @Provides
    fun provideLoadSystemDefaultSimUseCase(repository: SimRepository): LoadSystemDefaultSimUseCase =
        LoadSystemDefaultSimUseCase(repository)

    @Provides
    fun provideLoadSimChoiceUseCase(store: SimChoiceStore): LoadSimChoiceUseCase = LoadSimChoiceUseCase(store)

    @Provides
    fun provideSaveSimChoiceUseCase(store: SimChoiceStore): SaveSimChoiceUseCase = SaveSimChoiceUseCase(store)

    @Provides
    fun provideSetSimNotificationUseCase(store: SettingsStore): SetSimNotificationUseCase =
        SetSimNotificationUseCase(store)
}
