package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.usecase.ObserveSettingsUseCase
import com.m4isper.messagesapp.domain.usecase.SetAppLanguageUseCase
import com.m4isper.messagesapp.domain.usecase.SetChatTextSizeUseCase
import com.m4isper.messagesapp.domain.usecase.SetDefaultSimIdUseCase
import com.m4isper.messagesapp.domain.usecase.SetDynamicColorUseCase
import com.m4isper.messagesapp.domain.usecase.SetNotificationsEnabledUseCase
import com.m4isper.messagesapp.domain.usecase.SetQuietHoursUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeEndActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetSwipeStartActionUseCase
import com.m4isper.messagesapp.domain.usecase.SetThemeModeUseCase
import com.m4isper.messagesapp.domain.usecase.SetUnreadReminderMinutesUseCase
import dev.zacsweers.metro.Provides

// Use cases настроек: отдельный интерфейс, чтобы не превышать лимит функций
// на интерфейс в detekt. Собираются так же — composition root'ом.
interface SettingsUseCaseProviders {
    @Provides
    fun provideObserveSettingsUseCase(store: SettingsStore): ObserveSettingsUseCase = ObserveSettingsUseCase(store)

    @Provides
    fun provideSetThemeModeUseCase(store: SettingsStore): SetThemeModeUseCase = SetThemeModeUseCase(store)

    @Provides
    fun provideSetDynamicColorUseCase(store: SettingsStore): SetDynamicColorUseCase = SetDynamicColorUseCase(store)

    @Provides
    fun provideSetNotificationsEnabledUseCase(store: SettingsStore): SetNotificationsEnabledUseCase =
        SetNotificationsEnabledUseCase(store)

    @Provides
    fun provideSetDefaultSimIdUseCase(store: SettingsStore): SetDefaultSimIdUseCase = SetDefaultSimIdUseCase(store)

    @Provides
    fun provideSetAppLanguageUseCase(store: SettingsStore): SetAppLanguageUseCase = SetAppLanguageUseCase(store)

    @Provides
    fun provideSetSwipeStartActionUseCase(store: SettingsStore): SetSwipeStartActionUseCase =
        SetSwipeStartActionUseCase(store)

    @Provides
    fun provideSetSwipeEndActionUseCase(store: SettingsStore): SetSwipeEndActionUseCase =
        SetSwipeEndActionUseCase(store)

    @Provides
    fun provideSetUnreadReminderMinutesUseCase(store: SettingsStore): SetUnreadReminderMinutesUseCase =
        SetUnreadReminderMinutesUseCase(store)

    @Provides
    fun provideSetChatTextSizeUseCase(store: SettingsStore): SetChatTextSizeUseCase = SetChatTextSizeUseCase(store)

    @Provides
    fun provideSetQuietHoursUseCase(store: SettingsStore): SetQuietHoursUseCase = SetQuietHoursUseCase(store)
}
