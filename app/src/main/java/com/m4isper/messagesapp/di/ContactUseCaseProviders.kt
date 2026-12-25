package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ContactCardRepository
import com.m4isper.messagesapp.domain.usecase.BuildContactVCardUseCase
import dev.zacsweers.metro.Provides

// Отправка контакта карточкой vCard: отдельная группа провайдеров.
interface ContactUseCaseProviders {
    @Provides
    fun provideBuildContactVCardUseCase(cards: ContactCardRepository): BuildContactVCardUseCase =
        BuildContactVCardUseCase(cards)
}
