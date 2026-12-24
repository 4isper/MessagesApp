package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.ConversationCustomization
import com.m4isper.messagesapp.domain.repository.ConversationCustomizationStore
import kotlinx.coroutines.flow.Flow

class ObserveConversationCustomizationsUseCase(
    private val store: ConversationCustomizationStore,
) {
    operator fun invoke(): Flow<Map<Long, ConversationCustomization>> = store.observeCustomizations()
}

/** Сохраняет локальное оформление чата, обрезая пробелы и проверяя цвет. */
class SetConversationCustomizationUseCase(
    private val store: ConversationCustomizationStore,
) {
    suspend operator fun invoke(
        threadId: Long,
        customization: ConversationCustomization,
    ) {
        val normalized =
            ConversationCustomization(
                title = ConversationCustomization.normalizeTitle(customization.title),
                note = ConversationCustomization.normalizeNote(customization.note),
                colorIndex = ConversationCustomization.normalizeColor(customization.colorIndex),
            )
        store.setCustomization(threadId, normalized)
    }
}
