package com.m4isper.messagesapp.presentation.conversations.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import com.m4isper.messagesapp.domain.model.ConversationSummary

/**
 * «Отменить» возвращает строку в список, но LazyColumn по ключу удерживает прежний
 * первый видимый элемент: вставленная выше него строка остаётся за верхней границей
 * экрана, и кажется, что отмена не сработала. Дожидаемся перекладки кадра и
 * прокручиваем к восстановленному элементу.
 *
 * [indexOf] возвращает позицию элемента в LazyColumn (с учётом заголовков и
 * секций поиска) или -1, если показывать нечего — запрос всё равно считается
 * обработанным, чтобы не выстрелить позже.
 */
@Composable
internal fun RevealRestoredItem(
    listState: LazyListState,
    revealThreadIds: Set<Long>,
    onRevealHandled: () -> Unit,
    indexOf: (Set<Long>) -> Int,
) {
    val currentIndexOf by rememberUpdatedState(indexOf)
    val currentOnRevealHandled by rememberUpdatedState(onRevealHandled)
    LaunchedEffect(revealThreadIds) {
        if (revealThreadIds.isEmpty()) return@LaunchedEffect
        withFrameNanos { }
        val index = currentIndexOf(revealThreadIds)
        if (index >= 0) listState.scrollToItem(index)
        currentOnRevealHandled()
    }
}

/**
 * Новый или поднявшийся наверх диалог тоже встаёт выше якоря LazyColumn.
 * Если список стоял в самом верху, показываем его, а не оставляем за экраном;
 * если пользователь ниже по ленте — сохраняем его позицию.
 */
@Composable
internal fun KeepNewTopConversationsVisible(
    listState: LazyListState,
    conversations: List<ConversationSummary>,
) {
    val previousIds = remember { mutableListOf<Long>() }
    LaunchedEffect(conversations) {
        val ids = conversations.map { it.threadId }
        val previousFirst = previousIds.firstOrNull()
        val newAboveFirst = previousFirst != null && ids.firstOrNull() != previousFirst && previousFirst in ids
        if (newAboveFirst) {
            withFrameNanos { }
            val anchor = ids.indexOf(previousFirst)
            val stayedAtTop =
                anchor > 0 &&
                    listState.firstVisibleItemIndex == anchor &&
                    listState.firstVisibleItemScrollOffset == 0
            if (stayedAtTop) listState.scrollToItem(0)
        }
        previousIds.clear()
        previousIds.addAll(ids)
    }
}
