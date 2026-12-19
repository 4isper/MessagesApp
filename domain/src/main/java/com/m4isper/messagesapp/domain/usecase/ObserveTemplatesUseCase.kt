package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.TemplatesStore
import kotlinx.coroutines.flow.Flow

class ObserveTemplatesUseCase(
    private val store: TemplatesStore,
) {
    operator fun invoke(): Flow<List<String>> = store.observeTemplates()
}
