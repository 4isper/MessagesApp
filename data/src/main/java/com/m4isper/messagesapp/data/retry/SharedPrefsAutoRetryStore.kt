package com.m4isper.messagesapp.data.retry

import android.content.Context
import com.m4isper.messagesapp.domain.model.AutoRetry
import com.m4isper.messagesapp.domain.repository.AutoRetryStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Число автоматических попыток по ключу сообщения в приватных SharedPreferences.
 * Ключ совпадает с `Message.stableKey` (`sms-<id>` / `mms-<id>`); запись удаляется,
 * когда сообщение отправлено, исчезло или попытки исчерпаны.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsAutoRetryStore(
    context: Context,
) : AutoRetryStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun attempts(key: String): Int = prefs.getInt(key, 0)

    override fun recordAttempt(key: String): Int {
        val next = attempts(key) + 1
        prefs.edit().putInt(key, next).apply()
        return next
    }

    override fun clear(key: String) {
        if (prefs.contains(key)) prefs.edit().remove(key).apply()
    }

    companion object {
        private const val PREFS_NAME = "auto_retry"

        /** Ключ записи для сообщения; общий для планировщика, приёмника и очистки. */
        fun keyOf(
            messageId: Long,
            isMms: Boolean,
        ): String = AutoRetry.messageKey(messageId, isMms)
    }
}
