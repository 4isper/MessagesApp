package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Действие свайпа от начала строки: архив, удаление, блокировка, прочтение или «нет действия». */
class SetSwipeStartActionUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(action: SwipeAction) = store.setSwipeStartAction(action)
}
