package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.repository.ScheduledMessageStore
import com.m4isper.messagesapp.domain.usecase.UpdateScheduledMessageUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScheduledEditTest {
    private class FakeStore(
        initial: List<ScheduledMessage> = emptyList(),
    ) : ScheduledMessageStore {
        val messages = MutableStateFlow(initial)

        override fun observeScheduledMessages(): Flow<List<ScheduledMessage>> = messages

        override suspend fun add(message: ScheduledMessage) {
            messages.value = messages.value.filterNot { it.id == message.id } + message
        }

        override suspend fun remove(id: String) {
            messages.value = messages.value.filterNot { it.id == id }
        }
    }

    private val original =
        ScheduledMessage(
            id = "sched-1",
            address = "+79990001122",
            body = "Старый текст",
            sendAtMillis = 1_700_000_000_000L,
        )

    @Test
    fun `update replaces text and time and trims the body`() =
        runTest {
            val store = FakeStore(listOf(original))
            val update = UpdateScheduledMessageUseCase(store)

            val ok = update(original.copy(body = "  Новый текст  ", sendAtMillis = 1_800_000_000_000L))

            assertTrue(ok)
            val saved = store.messages.value.single()
            assertEquals("Новый текст", saved.body)
            assertEquals(1_800_000_000_000L, saved.sendAtMillis)
            assertEquals("+79990001122", saved.address)
        }

    @Test
    fun `blank text or missing id is rejected without touching the store`() =
        runTest {
            val store = FakeStore(listOf(original))
            val update = UpdateScheduledMessageUseCase(store)

            assertFalse(update(original.copy(body = "   ")))
            assertFalse(update(original.copy(id = "")))
            assertFalse(update(original.copy(sendAtMillis = 0L)))
            assertEquals(listOf(original), store.messages.value)
        }

    @Test
    fun `mms with subject or attachments is valid even with an empty body`() =
        runTest {
            val store = FakeStore(listOf(original))
            val update = UpdateScheduledMessageUseCase(store)
            val mms =
                original.copy(
                    body = "  ",
                    subject = " Тема ",
                    attachments =
                        listOf(
                            com.m4isper.messagesapp.domain.model.ScheduledAttachment(
                                "image/jpeg",
                                "photo.jpg",
                                "/tmp/photo.jpg",
                            ),
                        ),
                )

            assertTrue(update(mms))
            val saved = store.messages.value.single()
            assertEquals("", saved.body)
            assertEquals("Тема", saved.subject)
            assertTrue(saved.isMms)
            assertFalse(update(original.copy(body = "   ")))
        }
}
