package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.threadIdOfKey
import com.m4isper.messagesapp.domain.repository.DraftStore
import com.m4isper.messagesapp.domain.usecase.SaveDraftUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SaveDraftUseCaseTest {
    private class FakeDraftStore : DraftStore {
        val saved = mutableMapOf<String, String>()
        val cleared = mutableListOf<String>()

        override suspend fun load(key: String): String = saved[key].orEmpty()

        override suspend fun save(
            key: String,
            text: String,
        ) {
            saved[key] = text
        }

        override suspend fun clear(key: String) {
            saved.remove(key)
            cleared += key
        }

        override fun observeDrafts(): Flow<Map<String, String>> = flowOf(saved.toMap())

        override suspend fun prune(existingThreadIds: Set<Long>) {
            saved.keys
                .filter { key ->
                    val threadId = threadIdOfKey(key)
                    threadId != null && threadId !in existingThreadIds
                }.forEach(saved::remove)
        }
    }

    @Test
    fun `non blank text is stored`() =
        runTest {
            val store = FakeDraftStore()
            SaveDraftUseCase(store)("thread:1", "Привет")
            assertEquals("Привет", store.saved["thread:1"])
            assertEquals(emptyList<String>(), store.cleared)
        }

    @Test
    fun `blank text clears the draft instead of storing it`() =
        runTest {
            val store = FakeDraftStore()
            store.saved["thread:1"] = "Старый черновик"
            SaveDraftUseCase(store)("thread:1", "   ")
            assertEquals(emptyMap<String, String>(), store.saved)
            assertEquals(listOf("thread:1"), store.cleared)
        }
}
