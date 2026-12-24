package com.m4isper.messagesapp.domain.usecase

import com.m4isper.messagesapp.domain.conversations.looksLikeServiceAddress
import com.m4isper.messagesapp.domain.model.AutoReply
import com.m4isper.messagesapp.domain.model.SendMessageResult
import com.m4isper.messagesapp.domain.model.isAutoReplyActive
import com.m4isper.messagesapp.domain.repository.AutoReplyHistory
import com.m4isper.messagesapp.domain.repository.MessageSender
import com.m4isper.messagesapp.domain.repository.SettingsStore
import kotlinx.coroutines.flow.first
import java.time.ZoneId

/**
 * Автоответ на входящее SMS: отвечает шаблоном, если автоответ включён и активен
 * по расписанию, отправитель не сервисный, это не петля с таким же текстом,
 * с последнего ответа прошло не меньше 6 часов и дневной лимит не исчерпан.
 */
class AutoReplyUseCase(
    private val settingsStore: SettingsStore,
    private val history: AutoReplyHistory,
    private val sender: MessageSender,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    suspend operator fun invoke(
        threadId: Long?,
        address: String,
        body: String,
    ): Boolean {
        val now = clock()
        val settings = settingsStore.observeSettings().first()
        val reply = AutoReply.normalizeText(settings.autoReplyText)
        val queued =
            canReply(settings.isAutoReplyActive(now, zone()), reply, address, body, now) &&
                sender.send(threadId, address, reply, subscriptionId = null) is SendMessageResult.Queued
        if (queued) history.record(address, now)
        return queued
    }

    private suspend fun canReply(
        active: Boolean,
        reply: String,
        address: String,
        body: String,
        now: Long,
    ): Boolean {
        val validTarget = reply.isNotEmpty() && address.isNotBlank() && !looksLikeServiceAddress(address)
        val notLoop = !body.trim().equals(reply, ignoreCase = true)
        val eligible = active && validTarget && notLoop
        return eligible && withinLimits(address, now)
    }

    private suspend fun withinLimits(
        address: String,
        now: Long,
    ): Boolean {
        val last = history.lastReplyAt(address)
        val cooldownOk = last <= 0L || now - last >= AutoReply.MIN_INTERVAL_MILLIS
        val dailyOk = history.countSince(now - AutoReply.MILLIS_PER_DAY) < AutoReply.DAILY_LIMIT
        return cooldownOk && dailyOk
    }
}
