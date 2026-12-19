package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SimChoiceStore

class LoadSimChoiceUseCase(
    private val store: SimChoiceStore,
) {
    suspend operator fun invoke(key: String): Int? = store.chosenSim(key)
}
