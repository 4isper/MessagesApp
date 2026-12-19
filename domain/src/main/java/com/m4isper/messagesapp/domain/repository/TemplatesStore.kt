package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/** Локальные шаблоны быстрых ответов для композера (порядок добавления сохраняется). */
interface TemplatesStore {
    fun observeTemplates(): Flow<List<String>>

    suspend fun addTemplate(text: String)

    suspend fun removeTemplate(text: String)
}
