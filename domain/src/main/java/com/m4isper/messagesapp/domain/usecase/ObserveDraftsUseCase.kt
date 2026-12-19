package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.DraftStore
import kotlinx.coroutines.flow.Flow

/** Наблюдает черновики: список диалогов показывает «Черновик: …» в строке. */
class ObserveDraftsUseCase(
    private val store: DraftStore,
) {
    operator fun invoke(): Flow<Map<String, String>> = store.observeDrafts()
}
