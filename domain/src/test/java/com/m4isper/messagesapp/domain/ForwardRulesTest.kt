package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.matchingForwardRules
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.repository.ForwardRulesStore
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.usecase.ForwardIncomingUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ForwardRulesTest {
    private class FakeStore : ForwardRulesStore {
        val state = MutableStateFlow(ForwardRules())

        override fun observeRules(): Flow<ForwardRules> = state

        override suspend fun setRules(rules: ForwardRules) {
            state.value = rules
        }
    }

    private class FakeSender : MessageSender {
        val sent = mutableListOf<Triple<String, String, Int?>>()
        var result: SendMessageResult = SendMessageResult.Queued(1L)

        override suspend fun send(
            threadId: Long?,
            address: String,
            body: String,
            subscriptionId: Int?,
        ): SendMessageResult {
            sent += Triple(address, body, subscriptionId)
            return result
        }

        override suspend fun resend(
            message: Message,
            subscriptionId: Int?,
        ): SendMessageResult = result
    }

    private val rules =
        ForwardRules(
            listOf(
                ForwardRule(id = "1", sourcePattern = "+7999*", target = "+79990005555"),
                ForwardRule(id = "2", keyword = "код", target = "+79990006666"),
                ForwardRule(id = "3", sourcePattern = "900", keyword = "банк", target = "+79990007777"),
                ForwardRule(id = "4", target = "+79990008888"),
                ForwardRule(id = "5", sourcePattern = "+79990001122", target = "+79990001122"),
            ),
        )

    @Test
    fun `mask and keyword rules match independently and together and need at least one condition`() {
        val byMask = matchingForwardRules("+79990001122", "Привет", rules).map { it.id }
        assertEquals(listOf("1", "5"), byMask)
        val byWord = matchingForwardRules("+79999999999", "Ваш КОД 123", rules).map { it.id }
        assertEquals(listOf("1", "2"), byWord)
        val byBoth = matchingForwardRules("900", "Банк: код 999", rules).map { it.id }
        assertEquals(listOf("2", "3"), byBoth)
        val noMatch = matchingForwardRules("4950000000", "Просто текст", rules)
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun `use case forwards via incoming sim deduplicates targets and skips self-forwarding`() =
        runTest {
            val store = FakeStore().apply { state.value = rules }
            val sender = FakeSender()
            val useCase = ForwardIncomingUseCase(store, sender)

            val forwarded = useCase("+79990001122", "Привет", subscriptionId = 2)

            assertEquals(1, forwarded)
            assertEquals(listOf(Triple("+79990005555", "Привет", 2)), sender.sent)
        }

    @Test
    fun `rejected send is not counted and identical targets are forwarded once`() =
        runTest {
            val duplicateRules =
                ForwardRules(
                    listOf(
                        ForwardRule(id = "a", keyword = "код", target = "+79990005555"),
                        ForwardRule(id = "b", sourcePattern = "+7999*", target = "+79990005555"),
                    ),
                )
            val store = FakeStore().apply { state.value = duplicateRules }
            val sender = FakeSender()
            val useCase = ForwardIncomingUseCase(store, sender)

            assertEquals(1, useCase("+79990001122", "Код 42"))
            assertEquals(1, sender.sent.size)

            sender.result = SendMessageResult.Rejected(com.m4isper.messagesapp.domain.model.SendFailureReason.FAILED)
            assertEquals(0, useCase("+79990001122", "Код 42"))
            assertEquals(2, sender.sent.size)
        }
}
