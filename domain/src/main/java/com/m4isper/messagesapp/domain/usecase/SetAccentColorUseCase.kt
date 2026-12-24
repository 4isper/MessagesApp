package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.AccentColor
import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Выбирает акцентную палитру брендовой темы (когда динамические цвета выключены). */
class SetAccentColorUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(color: AccentColor) = store.setAccentColor(color)
}
