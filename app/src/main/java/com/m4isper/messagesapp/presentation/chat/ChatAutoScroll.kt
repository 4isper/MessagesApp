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

/**
 * Нужно ли при открытии чата встать на первое непрочитанное вместо низа ленты.
 * [visibleOffset] — смещение элемента с разделителем «Непрочитанные» после прокрутки
 * вниз; `null`, если он не попал в окно, отрицательное — разделитель срезан сверху.
 * Тогда блок непрочитанных не помещается на экран и читать его удобнее с начала.
 */
internal fun shouldScrollToUnread(
    unreadItemIndex: Int,
    visibleOffset: Int?,
): Boolean = unreadItemIndex >= 0 && (visibleOffset == null || visibleOffset < 0)

/** Показывать ли круглую стрелку «к последним»: пользователь выше низа или пришли новые снизу. */
internal fun shouldShowScrollToLatest(
    canScrollDown: Boolean,
    hasNewBelow: Boolean,
): Boolean = canScrollDown || hasNewBelow
