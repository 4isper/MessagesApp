package com.m4isper.messagesapp.presentation.chat

/**
 * Докручивать ли ленту к последнему сообщению после её роста.
 *
 * Автоскролл срабатывает, только когда пользователь и так был у нижнего края
 * ([lastVisibleIndex] — последний видимый элемент до вставки, [previousItemCount] —
 * число элементов до вставки) или когда он сам только что отправил сообщение.
 * Иначе лента остаётся на месте чтения, а поверх показывается кнопка «к последним».
 */
internal fun shouldAutoScrollToLatest(
    previousItemCount: Int,
    lastVisibleIndex: Int,
    ownMessageAppended: Boolean,
): Boolean = ownMessageAppended || (previousItemCount > 0 && lastVisibleIndex >= previousItemCount - 1)
