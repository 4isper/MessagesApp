package com.m4isper.messagesapp.presentation.security

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Что уже открыто по PIN в текущем сеансе: закрытый чат спрашивает PIN один раз,
 * а уход приложения в фон или его перезапуск сбрасывают отметки.
 */
@Inject
@SingleIn(AppScope::class)
class ChatLockSession {
    private val _unlockedThreadIds = MutableStateFlow<Set<Long>>(emptySet())
    val unlockedThreadIds: StateFlow<Set<Long>> = _unlockedThreadIds.asStateFlow()

    private val _lockedListUnlocked = MutableStateFlow(false)
    val lockedListUnlocked: StateFlow<Boolean> = _lockedListUnlocked.asStateFlow()

    /** Закрытый диалог уже открыт в этом сеансе: по PIN или с экрана закрытых чатов. */
    fun isUnlocked(threadId: Long): Boolean = _lockedListUnlocked.value || threadId in _unlockedThreadIds.value

    fun unlock(threadId: Long) {
        _unlockedThreadIds.update { ids -> ids + threadId }
    }

    /** Экран закрытых чатов открыт по PIN: до конца сеанса открыты и все закрытые диалоги. */
    fun unlockLockedList() {
        _lockedListUnlocked.value = true
    }

    /** Приложение снова заперто: следующий вход в закрытый чат опять спросит PIN. */
    fun clear() {
        _unlockedThreadIds.value = emptySet()
        _lockedListUnlocked.value = false
    }
}
