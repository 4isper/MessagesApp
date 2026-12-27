package com.m4isper.messagesapp.presentation.chat

import com.m4isper.messagesapp.domain.model.MmsAttachmentDraft
import com.m4isper.messagesapp.domain.model.RepeatRule
import com.m4isper.messagesapp.domain.model.ScheduledMessage
import com.m4isper.messagesapp.domain.usecase.AddScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.CancelScheduledMessageUseCase
import com.m4isper.messagesapp.domain.usecase.ClearDraftUseCase
import com.m4isper.messagesapp.presentation.scheduled.ScheduledAttachmentFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.util.UUID

/** Постановка и отмена отложенных SMS/MMS: запись в хранилище, будильник и очистка черновика. */
internal class ChatScheduledDraft(
    private val scope: CoroutineScope,
    private val alarmScheduler: ScheduledSendAlarmScheduler,
    private val addScheduledMessage: AddScheduledMessageUseCase,
    private val cancelScheduledMessage: CancelScheduledMessageUseCase,
    private val clearDraft: ClearDraftUseCase,
    private val attachmentFiles: ScheduledAttachmentFiles,
) {
    /** Ставит сообщение в расписание; false — вложения не сохранились, черновик не тронут. */
    fun schedule(
        threadId: Long?,
        address: String,
        text: String,
        sendAtMillis: Long,
        subscriptionId: Int?,
        draftKey: String,
        repeat: RepeatRule = RepeatRule.NONE,
        repeatDays: Set<DayOfWeek> = emptySet(),
        subject: String = "",
        attachments: List<MmsAttachmentDraft> = emptyList(),
    ): Boolean {
        val messageId = UUID.randomUUID().toString()
        val savedAttachments = attachmentFiles.save(messageId, attachments)
        if (savedAttachments.size != attachments.size) {
            // Не удалось сохранить вложения: не теряем черновик и не ставим неполную MMS.
            attachmentFiles.remove(messageId)
            return false
        }
        val message =
            ScheduledMessage(
                id = messageId,
                address = address,
                body = text,
                sendAtMillis = sendAtMillis,
                subscriptionId = subscriptionId,
                threadId = threadId,
                repeat = repeat,
                repeatDays = repeatDays,
                subject = subject.trim(),
                attachments = savedAttachments,
            )
        scope.launch {
            addScheduledMessage(message)
            alarmScheduler.schedule(message)
            clearDraft(draftKey)
        }
        return true
    }

    fun cancel(id: String) {
        alarmScheduler.cancel(id)
        scope.launch { cancelScheduledMessage(id) }
    }

    /** Возвращает отменённое сообщение в расписание (Undo в снекбаре). */
    fun restore(message: ScheduledMessage) {
        scope.launch {
            addScheduledMessage(message)
            alarmScheduler.schedule(message)
        }
    }
}
