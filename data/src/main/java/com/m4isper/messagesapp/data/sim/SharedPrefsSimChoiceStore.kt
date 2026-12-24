package com.m4isper.messagesapp.data.sim

import android.content.Context
import com.m4isper.messagesapp.domain.conversations.threadIdOfKey
import com.m4isper.messagesapp.domain.repository.SimChoiceStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Выбор SIM по диалогам в приватных SharedPreferences: ключ диалога → id подписки.
 * Отсутствие ключа означает «SIM по умолчанию».
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SharedPrefsSimChoiceStore(
    context: Context,
) : SimChoiceStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun chosenSim(key: String): Int? = prefs.getInt(key, NO_CHOICE).takeIf { it >= 0 }

    override suspend fun setChosenSim(
        key: String,
        subscriptionId: Int?,
    ) {
        val editor = prefs.edit()
        if (subscriptionId == null) editor.remove(key) else editor.putInt(key, subscriptionId)
        editor.apply()
    }

    override suspend fun prune(existingThreadIds: Set<Long>) {
        val stale =
            prefs.all.keys.filter { key ->
                val threadId = threadIdOfKey(key)
                threadId != null && threadId !in existingThreadIds
            }
        if (stale.isEmpty()) return
        val editor = prefs.edit()
        stale.forEach(editor::remove)
        editor.apply()
    }

    private companion object {
        const val PREFS_NAME = "sim_choice"
        const val NO_CHOICE = -1
    }
}
