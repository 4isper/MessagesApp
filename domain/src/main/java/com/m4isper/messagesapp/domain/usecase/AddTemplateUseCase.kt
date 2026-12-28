package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.model.MessageTemplate
import com.m4isper.messagesapp.domain.repository.TemplatesStore
import java.util.UUID

class AddTemplateUseCase(
    private val store: TemplatesStore,
) {
    suspend operator fun invoke(
        text: String,
        category: String = "",
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        store.addTemplate(
            MessageTemplate(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                category = category.trim(),
            ),
        )
    }
}
