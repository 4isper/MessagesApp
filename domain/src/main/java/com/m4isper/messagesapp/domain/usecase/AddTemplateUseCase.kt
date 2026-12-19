package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.TemplatesStore

class AddTemplateUseCase(
    private val store: TemplatesStore,
) {
    suspend operator fun invoke(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) store.addTemplate(trimmed)
    }
}
