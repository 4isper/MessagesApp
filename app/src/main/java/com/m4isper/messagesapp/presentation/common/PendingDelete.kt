package com.m4isper.messagesapp.presentation.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/** Окно отмены удаления: id скрыты из списка, пока идёт таймер. */
data class DeleteWindow(
    val threadIds: Set<Long> = emptySet(),
    /** Таймер истёк, удаление выполняется: снекбар с отменой пора закрыть. */
    val closing: Boolean = false,
)

/**
 * Отложенное удаление диалогов: строки исчезают из списка сразу, а провайдер
 * чистится через [UNDO_TIMEOUT_MILLIS] — всё это время удаление можно отменить.
 * Таймер окна живёт здесь, чтобы снекбар и момент фактического удаления не
 * расходились, как в «Контактах».
 */
class PendingDelete(
    private val scope: CoroutineScope,
    private val deleteConversation: suspend (Long) -> Boolean,
    private val onFailure: () -> Unit,
) {
    private val _window = MutableStateFlow<DeleteWindow?>(null)
    val window: StateFlow<DeleteWindow?> = _window.asStateFlow()
    private var job: Job? = null

    /** Ставит диалог в очередь удаления; повторный вызов добавляет его в то же окно. */
    fun stage(threadId: Long) {
        if (_window.value?.closing == true) return
        job?.cancel()
        _window.value = DeleteWindow(threadIds = _window.value?.threadIds.orEmpty() + threadId)
        job = scope.launch { commitAfterTimeout() }
    }

    private suspend fun commitAfterTimeout() {
        delay(UNDO_TIMEOUT_MILLIS)
        val ids = _window.value?.threadIds.orEmpty()
        _window.value = DeleteWindow(closing = true)
        val failure = ids.any { id -> !deleteConversation(id) }
        if (job === coroutineContext[Job]) job = null
        if (failure) onFailure()
    }

    /** Отменяет удаление: диалоги возвращаются в список. После коммита — no-op. */
    fun undo() {
        if (_window.value?.closing == true) return
        job?.cancel()
        job = null
        _window.value = null
    }

    /** Окно закрыто (снекбар погашен) — сбрасываем состояние. */
    fun windowClosed() {
        _window.value = null
    }

    /** Экран уходит: не оставляем таймер и висящее окно. */
    fun clear() {
        job?.cancel()
        job = null
        _window.value = null
    }
}

/** Сколько висит снекбар с «Отменить» и отложено фактическое удаление. */
const val UNDO_TIMEOUT_MILLIS: Long = 4_000L
