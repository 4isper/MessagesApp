package com.m4isper.messagesapp.presentation.shortcuts

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.selectShortcutConversations
import com.m4isper.messagesapp.domain.model.ConversationSummary
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.notifications.ContactAvatars
import com.m4isper.messagesapp.presentation.incoming.IncomingSmsNotifier
import com.m4isper.messagesapp.presentation.intent.ACTION_OPEN_CHAT
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
import java.util.concurrent.atomic.AtomicReference

/**
 * Ярлыки на долгом нажатии иконки и цели Direct Share: до трёх диалогов,
 * сначала непрочитанные, затем свежие. Открывают переписку в приложении;
 * в системном меню «Поделиться» текст можно сразу отправить в этот диалог.
 */
object ConversationShortcuts {
    /** Категория ярлыков-целей Direct Share; совпадает с `share-target` в `res/xml/shortcuts.xml`. */
    const val SHARE_CATEGORY = "com.m4isper.messagesapp.category.SHARE_CHAT"

    private const val MAX_SHORTCUTS = 3
    private const val SHORTCUT_ID_PREFIX = "chat_"

    fun shortcutId(threadId: Long): String = "$SHORTCUT_ID_PREFIX$threadId"

    /** Номер диалога из id ярлыка; `null` — чужой или битый id. */
    fun threadIdOf(shortcutId: String?): Long? =
        shortcutId
            ?.takeIf { it.startsWith(SHORTCUT_ID_PREFIX) }
            ?.removePrefix(SHORTCUT_ID_PREFIX)
            ?.toLongOrNull()
            ?.takeIf { it > 0 }

    private val lastSignature = AtomicReference<String?>(null)

    suspend fun update(
        context: Context,
        conversations: List<ConversationSummary>,
        enabled: Boolean = true,
    ) {
        val app = context.applicationContext.withAppLanguage()
        val selected = if (enabled) selectShortcutConversations(conversations, MAX_SHORTCUTS) else emptyList()
        // Список меняется на каждое сообщение, а ярлыки — только когда меняется их состав/подпись.
        val signature =
            if (!enabled) {
                "locked"
            } else {
                selected.joinToString("|") { conversation ->
                    val primary = conversation.primary
                    "${conversation.threadId}:${conversation.title}:${primary?.address}:${primary?.contactId}:${primary?.photoUri}"
                }
            }
        if (lastSignature.getAndSet(signature) == signature) return
        val shortcuts = if (enabled) selected.map { conversation -> shortcutOf(app, conversation) } else emptyList()
        ShortcutManagerCompat.setDynamicShortcuts(app, shortcuts)
    }

    /**
     * Публикует долгоживущий ярлык диалога для уведомления-пузыря и Direct Share:
     * система показывает его в «Поделиться» и привязывает к пузырю.
     */
    fun publishChatShortcut(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        contactId: Long?,
    ): String {
        val app = context.applicationContext.withAppLanguage()
        val id = shortcutId(threadId)
        val intent = chatIntent(app, threadId, address, title, contactId)
        val icon =
            ContactAvatars.forAddress(app, address, title)?.adaptive
                ?: IconCompat.createWithResource(app, R.drawable.ic_shortcut_message)
        runCatching { ShortcutManagerCompat.pushDynamicShortcut(app, chatShortcut(app, id, title, intent, icon)) }
            .onFailure { error -> Log.w(TAG, "Publishing shortcut $id failed", error) }
        return id
    }

    private fun shortcutOf(
        app: Context,
        conversation: ConversationSummary,
    ): ShortcutInfoCompat {
        val icon =
            ContactAvatars.forConversation(app, conversation)?.adaptive
                ?: IconCompat.createWithResource(app, R.drawable.ic_shortcut_message)
        return chatShortcut(
            app = app,
            id = shortcutId(conversation.threadId),
            title = conversation.title,
            intent =
                chatIntent(
                    app = app,
                    threadId = conversation.threadId,
                    address = conversation.primary?.address.orEmpty(),
                    title = conversation.title,
                    contactId = conversation.primary?.contactId,
                ),
            icon = icon,
        )
    }

    private fun chatShortcut(
        app: Context,
        id: String,
        title: String,
        intent: Intent,
        icon: IconCompat,
    ): ShortcutInfoCompat {
        val label = title.ifBlank { app.getString(R.string.conversation_unknown) }.displayLabel()
        return ShortcutInfoCompat
            .Builder(app, id)
            .setShortLabel(label)
            .setLongLabel(app.getString(R.string.shortcut_chat_long, label))
            .setIcon(icon)
            .setIntent(intent)
            .setCategories(setOf(SHARE_CATEGORY))
            .setLongLived(true)
            .build()
    }

    private fun chatIntent(
        app: Context,
        threadId: Long,
        address: String,
        title: String,
        contactId: Long?,
    ): Intent =
        Intent(app, MainActivity::class.java).apply {
            action = ACTION_OPEN_CHAT
            putExtra(IncomingSmsNotifier.EXTRA_THREAD_ID, threadId)
            putExtra(IncomingSmsNotifier.EXTRA_ADDRESS, address)
            putExtra(IncomingSmsNotifier.EXTRA_TITLE, title)
            putExtra(IncomingSmsNotifier.EXTRA_CONTACT_ID, contactId ?: -1L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private const val TAG = "ConversationShortcuts"
}
