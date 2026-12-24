package com.m4isper.messagesapp.domain.repository

import com.m4isper.messagesapp.domain.model.MessageTemplate
import kotlinx.coroutines.flow.Flow

/** Локальные шаблоны быстрых ответов для композера (порядок добавления сохраняется). */
interface TemplatesStore {
    fun observeTemplates(): Flow<List<MessageTemplate>>

    suspend fun addTemplate(template: MessageTemplate)

    suspend fun removeTemplate(id: String)
}
