package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Действие свайпа от конца строки. */
class SetSwipeEndActionUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(action: SwipeAction) = store.setSwipeEndAction(action)
}
