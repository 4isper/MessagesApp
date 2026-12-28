package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.shouldArchiveByRules
import com.m4isper.messagesapp.domain.model.ArchiveRules
import com.m4isper.messagesapp.domain.repository.ArchiveRulesStore
import com.m4isper.messagesapp.domain.usecase.ShouldArchiveIncomingUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ArchiveRulesTest {
    private class FakeStore : ArchiveRulesStore {
        val state = MutableStateFlow(ArchiveRules())

        override fun observeRules(): Flow<ArchiveRules> = state

        override suspend fun setRules(rules: ArchiveRules) {
            state.value = rules
        }
    }

    @Test
    fun `keyword and mask rules match incoming address and body case-insensitively`() {
        val rules = ArchiveRules(keywords = setOf("Доставка"), patterns = setOf("+7999*", "900"))

        assertTrue(shouldArchiveByRules("+79990001122", "Ваша доставка в пути", rules))
        assertTrue(shouldArchiveByRules("+79990001122", "Привет", rules))
        assertTrue(shouldArchiveByRules("900", "", rules))
        assertFalse(shouldArchiveByRules("+79990001122", "Просто текст", ArchiveRules(keywords = setOf("доставка"))))
        assertFalse(shouldArchiveByRules("", "", ArchiveRules()))
    }

    @Test
    fun `use case skips empty rules and reads current rules from the store`() =
        runTest {
            val store = FakeStore()
            val useCase = ShouldArchiveIncomingUseCase(store)
            assertFalse(useCase("+79990001122", "доставка"))

            store.state.value = ArchiveRules(keywords = setOf("доставка"))
            assertTrue(useCase("+79990001122", "Ваша доставка"))
            assertFalse(useCase("+79990001122", "Что-то другое"))
        }
}
