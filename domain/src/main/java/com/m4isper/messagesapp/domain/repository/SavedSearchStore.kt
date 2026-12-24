package com.m4isper.messagesapp.domain.repository

import kotlinx.coroutines.flow.Flow

/** Сохранённые пользователем поисковые запросы (с операторами) для быстрого вызова. */
interface SavedSearchStore {
    fun observeSavedSearches(): Flow<List<String>>

    suspend fun add(query: String)

    suspend fun remove(query: String)
}
