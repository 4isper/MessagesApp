package com.m4isper.messagesapp.presentation.shortcuts

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.selectShortcutConversations
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.intent.ACTION_OPEN_CHAT
import com.m4isper.messagesapp.presentation.settings.withAppLanguage

/**
 * Ярлыки на долгом нажатии иконки: до трёх диалогов, сначала непрочитанные,
 * затем свежие. Открывают переписку в приложении.
 */
object ConversationShortcuts {
    private const val MAX_SHORTCUTS = 3

    suspend fun update(
        context: Context,
        conversations: List<ConversationSummary>,
        enabled: Boolean = true,
    ) {
        val app = context.applicationContext.withAppLanguage()
        val shortcuts =
            if (enabled) {
                selectShortcutConversations(conversations, MAX_SHORTCUTS)
                    .map { conversation -> shortcutOf(app, conversation) }
            } else {
                // Замок включён: динамические ярлыки с именами и превью не светим.
                emptyList()
            }
        ShortcutManagerCompat.setDynamicShortcuts(app, shortcuts)
    }

    private fun shortcutOf(
        app: Context,
        conversation: ConversationSummary,
    ): ShortcutInfoCompat {
        val title = conversation.title.ifBlank { app.getString(R.string.conversation_unknown) }.displayLabel()
        return ShortcutInfoCompat
            .Builder(app, "chat_${conversation.threadId}")
            .setShortLabel(title)
            .setLongLabel(app.getString(R.string.shortcut_chat_long, title))
            .setIcon(IconCompat.createWithResource(app, R.drawable.ic_shortcut_message))
            .setIntent(chatIntent(app, conversation))
            .build()
    }

    private fun chatIntent(
        app: Context,
        conversation: ConversationSummary,
    ): Intent =
        Intent(app, MainActivity::class.java).apply {
            action = ACTION_OPEN_CHAT
            putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, conversation.threadId)
            putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, conversation.primary?.address.orEmpty())
            putExtra(IncomingSmsNotifier.EXTRA_TITLE, conversation.title)
            putExtra(IncomingSmsNotifier.EXTRA_CONTACT_ID, conversation.primary?.contactId ?: -1L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
