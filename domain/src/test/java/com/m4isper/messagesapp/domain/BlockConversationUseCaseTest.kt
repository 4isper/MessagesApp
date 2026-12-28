package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.sameAddress
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.domain.model.Participant
import com.m4isper.messagesapp.domain.repository.BlockStore
import com.m4isper.messagesapp.domain.usecase.BlockConversationUseCase
import com.m4isper.messagesapp.domain.usecase.UnblockAddressUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BlockConversationUseCaseTest {
    private class FakeBlockStore : BlockStore {
        val addresses = MutableStateFlow<Set<String>>(emptySet())

        override fun observeBlockedAddresses(): Flow<Set<String>> = addresses

        override suspend fun block(address: String) {
            addresses.value = addresses.value + address
        }

        override suspend fun unblock(address: String) {
            addresses.value = addresses.value.filterNot { sameAddress(it, address) }.toSet()
        }

        override suspend fun isBlocked(address: String): Boolean = addresses.value.any { sameAddress(it, address) }

        override fun observeBlockedKeywords(): Flow<Set<String>> = MutableStateFlow(emptySet())

        override suspend fun setBlockedKeywords(keywords: Set<String>) = Unit

        override suspend fun isKeywordBlocked(body: String): Boolean = false
    }

    private fun conversation(vararg addresses: String) =
        ConversationSummary(
            threadId = 1L,
            participants = addresses.map { Participant(address = it) },
            snippet = "",
            dateMillis = 0L,
            unreadCount = 0,
            messageCount = 1,
        )

    @Test
    fun `blocks every participant of a group conversation`() =
        runTest {
            val store = FakeBlockStore()
            BlockConversationUseCase(store)(conversation("+79990000001", "+79990000002"))
            assertEquals(setOf("+79990000001", "+79990000002"), store.addresses.value)
        }

    @Test
    fun `skips blank addresses`() =
        runTest {
            val store = FakeBlockStore()
            BlockConversationUseCase(store)(conversation("", "+79990001122"))
            assertEquals(setOf("+79990001122"), store.addresses.value)
        }

    @Test
    fun `unblock removes the number in any formatting`() =
        runTest {
            val store = FakeBlockStore()
            store.block("+79990001122")
            UnblockAddressUseCase(store)("8 999 000-11-22")
            assertTrue(store.addresses.value.isEmpty())
        }
}
