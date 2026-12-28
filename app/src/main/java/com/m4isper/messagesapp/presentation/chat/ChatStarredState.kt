package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.usecase.ObserveStarredKeysUseCase
import com.m4isper.messagesapp.domain.usecase.SetMessageStarredUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Звёздочки открытого чата: набор ключей избранного и переключение из меню сообщения. */
internal class ChatStarredState(
    private val scope: CoroutineScope,
    observeStarredKeys: ObserveStarredKeysUseCase,
    private val setMessageStarred: SetMessageStarredUseCase,
) {
    val keys = MutableStateFlow<Set<String>>(emptySet())

    init {
        scope.launch {
            observeStarredKeys()
                .catch { emit(emptySet()) }
                .collect { value -> keys.value = value }
        }
    }

    fun toggle(message: Message) {
        val key = message.stableKey
        val starred = key !in keys.value
        scope.launch { setMessageStarred(key, starred) }
    }

    suspend fun clear(key: String) {
        setMessageStarred(key, false)
    }
}
