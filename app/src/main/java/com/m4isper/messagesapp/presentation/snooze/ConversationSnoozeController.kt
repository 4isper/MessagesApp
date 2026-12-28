package com.m4isper.messagesapp.presentation.snooze

import com.m4isper.messagesapp.domain.usecase.ClearConversationSnoozeUseCase
import com.m4isper.messagesapp.domain.usecase.SetConversationSnoozedUntilUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Откладывает чат до срока и будит его досрочно; флаг и будильник всегда ставятся вместе. */
class ConversationSnoozeController(
    private val scope: CoroutineScope,
    private val setSnoozedUntil: SetConversationSnoozedUntilUseCase,
    private val clearSnooze: ClearConversationSnoozeUseCase,
    private val scheduler: SnoozeAlarmScheduler,
) {
    fun snooze(
        threadId: Long?,
        untilMillis: Long,
    ) {
        if (threadId == null || untilMillis <= System.currentTimeMillis()) return
        scope.launch {
            setSnoozedUntil(threadId, untilMillis)
            scheduler.schedule(threadId, untilMillis)
        }
    }

    fun wake(threadId: Long) {
        scheduler.cancel(threadId)
        scope.launch { clearSnooze(threadId) }
    }
}
