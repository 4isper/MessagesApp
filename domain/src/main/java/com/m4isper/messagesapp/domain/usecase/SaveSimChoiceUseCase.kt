package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SimChoiceStore

class SaveSimChoiceUseCase(
    private val store: SimChoiceStore,
) {
    suspend operator fun invoke(
        key: String,
        subscriptionId: Int?,
    ) = store.setChosenSim(key, subscriptionId)
}
