package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.usecase.ObservePinnedKeysUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessagePinnedUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Закреплённые сообщения открытого чата: упорядоченные ключи и переключение из меню. */
internal class ChatPinnedState(
    private val scope: CoroutineScope,
    observePinnedKeys: ObservePinnedKeysUseCase,
    private val setMessagePinned: SetMessagePinnedUseCase,
) {
    val keys = MutableStateFlow<List<String>>(emptyList())

    init {
        scope.launch {
            observePinnedKeys()
                .catch { emit(emptyList()) }
                .collect { value -> keys.value = value }
        }
    }

    fun toggle(message: Message) {
        val key = message.stableKey
        val pinned = key !in keys.value
        scope.launch { setMessagePinned(key, pinned) }
    }

    suspend fun clear(key: String) {
        setMessagePinned(key, false)
    }
}
