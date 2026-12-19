package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SettingsStore

/** Выбранный язык приложения: BCP-47 тег или пусто — язык системы. */
class SetAppLanguageUseCase(
    private val store: SettingsStore,
) {
    suspend operator fun invoke(language: String) {
        store.setAppLanguage(language.trim())
    }
}
