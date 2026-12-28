package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.repository.SavedSearchStore
import kotlinx.coroutines.flow.Flow

class ObserveSavedSearchesUseCase(
    private val store: SavedSearchStore,
) {
    operator fun invoke(): Flow<List<String>> = store.observeSavedSearches()
}

class SaveSearchUseCase(
    private val store: SavedSearchStore,
) {
    suspend operator fun invoke(query: String) = store.add(query)
}

class RemoveSavedSearchUseCase(
    private val store: SavedSearchStore,
) {
    suspend operator fun invoke(query: String) = store.remove(query)
}
