package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.TemplatesStore

class RemoveTemplateUseCase(
    private val store: TemplatesStore,
) {
    suspend operator fun invoke(text: String) = store.removeTemplate(text)
}
