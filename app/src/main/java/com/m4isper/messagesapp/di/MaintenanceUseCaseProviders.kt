package com.m4isper.messagesapp.di

import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import com.m4isper.messagesapp.domain.repository.ConversationFlagsStore
import com.m4isper.messagesapp.domain.repository.ConversationRepository
import com.m4isper.messagesapp.domain.repository.DraftStore
import com.m4isper.messagesapp.domain.repository.SettingsStore
import com.m4isper.messagesapp.domain.repository.SimChoiceStore
import com.m4isper.messagesapp.domain.repository.TrashRepository
import com.m4isper.messagesapp.domain.usecase.PruneOrphanChatDataUseCase
import com.m4isper.messagesapp.domain.usecase.SetAutoRetryFailedUseCase
import dev.zacsweers.metro.Provides

// Автоповтор неудачной отправки и обслуживание локальных данных чатов.
interface MaintenanceUseCaseProviders {
    @Provides
    fun provideSetAutoRetryFailedUseCase(store: SettingsStore): SetAutoRetryFailedUseCase =
        SetAutoRetryFailedUseCase(store)

    @Provides
    fun providePruneOrphanChatDataUseCase(
        conversations: ConversationRepository,
        flagsStore: ConversationFlagsStore,
        customizationStore: ConversationCustomizationStore,
        draftStore: DraftStore,
        simChoiceStore: SimChoiceStore,
        trash: TrashRepository,
    ): PruneOrphanChatDataUseCase =
        PruneOrphanChatDataUseCase(
            conversations = conversations,
            flagsStore = flagsStore,
            customizationStore = customizationStore,
            draftStore = draftStore,
            simChoiceStore = simChoiceStore,
            trash = trash,
        )
}
