package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import com.m4isper.messagesapp.MainActivity
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.domain.conversations.extractOtpCode
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.presentation.common.format.displayLabel
import com.m4isper.messagesapp.presentation.common.notifications.ContactAvatars
import com.m4isper.messagesapp.presentation.common.permissions.hasPermission
import com.m4isper.messagesapp.presentation.settings.withAppLanguage
import com.m4isper.messagesapp.presentation.shortcuts.ConversationShortcuts

/**
 * Уведомления о входящих SMS: MessagingStyle с историей переписки, быстрый ответ
 * и «Прочитано» прямо из шторки, тап — сразу в диалог. Активный диалог получает
 * метаданные пузыря, чтобы его можно было свернуть в плавающее окно.
 */
@Suppress("TooManyFunctions", "LargeClass") // Осознанно: уведомление, его содержимое, действия и каналы в одном месте.
object IncomingSmsNotifier {
    const val CHANNEL_ID = "messages"
    const val CHANNEL_ID_MUTED = "messages_silent"
    const val EXTRA_THREAD_ID = "com.m4isper.messagesapp.extra.THREAD_ID"
    const val EXTRA_ADDRESS = "com.m4isper.messagesapp.extra.ADDRESS"
    const val EXTRA_TITLE = "com.m4isper.messagesapp.extra.TITLE"
    const val EXTRA_CONTACT_ID = "com.m4isper.messagesapp.extra.CONTACT_ID"
    const val EXTRA_COPY_CODE = "com.m4isper.messagesapp.extra.COPY_CODE"
    const val KEY_REPLY_TEXT = "com.m4isper.messagesapp.extra.REPLY_TEXT"
    private const val COPY_CODE_REQUEST_OFFSET = 200_000
    private const val BUBBLE_REQUEST_OFFSET = 100_000
    private const val REMINDER_REPLY_OFFSET = 700_000

    fun ensureChannel(context: Context) {
        val ui = context.withAppLanguage()
        val manager = ui.getSystemService(NotificationManager::class.java) ?: return
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                ui.getString(R.string.notification_channel_messages),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = ui.getString(R.string.notification_channel_description)
                setAllowBubbles(true)
            }
        val muted =
            NotificationChannel(
                CHANNEL_ID_MUTED,
                ui.getString(R.string.notification_channel_messages_silent),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = ui.getString(R.string.notification_channel_description)
                setSound(null, null)
                enableVibration(false)
                setAllowBubbles(false)
            }
        // Повторный вызов с тем же id обновляет названия и описания каналов: они
        // следуют за выбранным языком приложения, не дожидаясь переустановки.
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(muted)
    }

    fun notifyIncoming(
        context: Context,
        threadId: Long,
        address: String,
        contactId: Long?,
        title: String,
        history: List<Message>,
        muted: Boolean = false,
        hideContent: Boolean = false,
        reminderDelayMillis: Long = UnreadReminderScheduler.DEFAULT_DELAY_MS,
        soundUri: String? = null,
        vibrate: Boolean = true,
        reminder: Boolean = false,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return
        }
        val ui = context.withAppLanguage()
        val manager = ui.getSystemService(NotificationManager::class.java) ?: return
        val channelId = resolveChannel(ui, manager, threadId, title, muted, soundUri, vibrate)
        val notification =
            buildNotification(ui, channelId, threadId, address, contactId, title, history, muted, hideContent, reminder)
        manager.notify(threadId.toInt(), notification.build())
        if (!muted && reminderDelayMillis > 0) {
            UnreadReminderScheduler.schedule(ui, threadId, address, title, contactId, reminderDelayMillis)
        } else {
            UnreadReminderScheduler.cancel(ui, threadId)
        }
    }

    /**
     * Канал уведомления: обычный или беззвучный, либо отдельный канал диалога
     * со своим звуком и вибрацией. Настройки канала в Android неизменяемы, поэтому
     * вариант настройки входит в id канала.
     */
    private fun resolveChannel(
        context: Context,
        manager: NotificationManager,
        threadId: Long,
        title: String,
        muted: Boolean,
        soundUri: String?,
        vibrate: Boolean,
    ): String {
        ensureChannel(context)
        if (muted) return CHANNEL_ID_MUTED
        return if (soundUri == null && vibrate) {
            CHANNEL_ID
        } else {
            val id = "chat_${threadId}_${soundUri?.hashCode() ?: 0}_${if (vibrate) 1 else 0}"
            val channel =
                NotificationChannel(
                    id,
                    context.getString(R.string.notification_channel_chat, title.displayLabel()),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.notification_channel_description)
                    setAllowBubbles(true)
                    if (soundUri != null) {
                        setSound(
                            Uri.parse(soundUri),
                            AudioAttributes
                                .Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        )
                    }
                    enableVibration(vibrate)
                }
            manager.createNotificationChannel(channel)
            id
        }
    }

    private fun buildNotification(
        context: Context,
        channelId: String,
        threadId: Long,
        address: String,
        contactId: Long?,
        title: String,
        history: List<Message>,
        muted: Boolean,
        hideContent: Boolean,
        reminder: Boolean,
    ): NotificationCompat.Builder {
        val latestIncoming = history.lastOrNull { !it.isOutgoing }
        val previewText = latestIncoming?.let { previewOf(context, it) }.orEmpty()
        // При включённом FLAG_SECURE (secure window) шторка и локскрин не показывают текст.
        val otpCode = if (hideContent) null else latestIncoming?.let { extractOtpCode(it.body) }
        val unreadCount = history.count { message -> !message.isOutgoing && !message.isRead }.coerceAtLeast(1)
        val content = contentIntent(context, threadId, address, title, contactId)
        val builder =
            NotificationCompat
                .Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_message)
                .setColor(ContextCompat.getColor(context, R.color.brand_teal))
                .setContentIntent(content)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setNumber(unreadCount)
                .setPriority(if (muted) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
        addActions(builder, context, threadId, address, reminder)
        applyContent(builder, context, title, address, history, hideContent, previewText)
        if (otpCode != null) {
            builder.addAction(copyCodeAction(context, threadId, otpCode))
        }
        if (!muted && !hideContent) {
            applyBubble(builder, context, threadId, address, title, contactId)
        }
        return builder
    }

    /**
     * Действия уведомления. Напоминание о непрочитанном выводит «Напомнить позже» в первых
     * трёх кнопках, которые видны в шторке; у обычного уведомления порядок привычный.
     */
    private fun addActions(
        builder: NotificationCompat.Builder,
        context: Context,
        threadId: Long,
        address: String,
        reminder: Boolean,
    ) {
        val reply = replyAction(context, threadId, address)
        val call = callAction(context, address)
        val markRead = markReadAction(context, threadId)
        val remindLater = remindLaterAction(context, threadId, address)
        val block = blockAction(context, threadId, address)
        if (reminder) {
            builder
                .addAction(reply)
                .addAction(markRead)
                .addAction(remindLater)
                .addAction(call)
                .addAction(block)
        } else {
            builder
                .addAction(reply)
                .addAction(call)
                .addAction(markRead)
                .addAction(block)
                .addAction(remindLater)
        }
    }

    /** Пузырь поверх других приложений для активного диалога; беззвучные и скрытые не пузырятся. */
    private fun applyBubble(
        builder: NotificationCompat.Builder,
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        contactId: Long?,
    ) {
        val shortcutId = ConversationShortcuts.publishChatShortcut(context, threadId, address, title, contactId)
        // Система требует изменяемый PendingIntent для пузыря: она дописывает в него
        // свои данные при разворачивании. Для обычного тапа остаётся неизменяемый.
        val bubbleIntent =
            chatPendingIntent(context, threadId, address, title, contactId, BUBBLE_REQUEST_OFFSET, mutable = true)
        val bubbleIcon =
            ContactAvatars.forAddress(context, address, title)?.adaptive
                ?: IconCompat.createWithResource(context, R.drawable.ic_shortcut_message)
        val bubble =
            NotificationCompat.BubbleMetadata
                .Builder(bubbleIntent, bubbleIcon)
                .setDesiredHeight(BUBBLE_HEIGHT_DP)
                .setAutoExpandBubble(false)
                .build()
        builder
            .setShortcutId(shortcutId)
            .setBubbleMetadata(bubble)
    }

    private fun applyContent(
        builder: NotificationCompat.Builder,
        context: Context,
        title: String,
        address: String,
        history: List<Message>,
        hideContent: Boolean,
        previewText: String,
    ) {
        if (hideContent) {
            builder
                .setContentTitle(context.getString(R.string.notification_hidden_title))
                .setContentText(context.getString(R.string.notification_hidden_text))
        } else {
            builder
                .setContentTitle(title.displayLabel())
                .setContentText(previewText)
                .setStyle(messagingStyle(context, title, address, history))
        }
    }

    private fun copyCodeAction(
        context: Context,
        threadId: Long,
        code: String,
    ): NotificationCompat.Action {
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_COPY_CODE, code)
            }
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                threadId.toInt() + COPY_CODE_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_copy,
                context.getString(R.string.notification_action_copy_code),
                pendingIntent,
            ).build()
    }

    private fun contentIntent(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        contactId: Long?,
    ): PendingIntent = chatPendingIntent(context, threadId, address, title, contactId, offset = 0, mutable = false)

    @Suppress("LongParameterList") // Осознанно: параметры тапа по уведомлению нужны обоим PendingIntent.
    private fun chatPendingIntent(
        context: Context,
        threadId: Long,
        address: String,
        title: String,
        contactId: Long?,
        offset: Int,
        mutable: Boolean,
    ): PendingIntent {
        val tapIntent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
                putExtra(EXTRA_TITLE, title)
                if (contactId != null) putExtra(EXTRA_CONTACT_ID, contactId)
            }
        val mutability =
            when {
                !mutable -> PendingIntent.FLAG_IMMUTABLE
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> PendingIntent.FLAG_MUTABLE
                else -> 0
            }
        return PendingIntent.getActivity(
            context,
            threadId.toInt() + offset,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutability,
        )
    }

    fun cancel(
        context: Context,
        threadId: Long,
    ) {
        context.getSystemService(NotificationManager::class.java)?.cancel(threadId.toInt())
        UnreadReminderScheduler.cancel(context, threadId)
    }

    /** Уведомления выключены в настройках приложения: убираем уже показанные. */
    fun cancelAll(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancelAll()
    }

    private fun messagingStyle(
        context: Context,
        title: String,
        address: String,
        history: List<Message>,
    ): NotificationCompat.MessagingStyle {
        val user =
            Person
                .Builder()
                .setName(context.getString(R.string.notification_you))
                .setImportant(true)
                .build()
        val style = NotificationCompat.MessagingStyle(user)
        val sender =
            Person
                .Builder()
                .setName(title.displayLabel())
                .setKey(address)
                .setImportant(true)
                .apply {
                    ContactAvatars.forAddress(context, address, title)?.plain?.let { icon -> setIcon(icon) }
                }.build()
        history.takeLast(HISTORY_LIMIT).forEach { message ->
            val text = previewOf(context, message)
            if (message.isOutgoing) {
                style.addMessage(text, message.timestampMillis, user)
            } else {
                style.addMessage(text, message.timestampMillis, sender)
            }
        }
        return style
    }

    private fun previewOf(
        context: Context,
        message: Message,
    ): String =
        if (message.isMms && message.body.isBlank()) {
            context.getString(R.string.chat_mms_placeholder)
        } else {
            message.body
        }

    internal fun replyAction(
        context: Context,
        threadId: Long,
        address: String,
        fromReminder: Boolean = false,
    ): NotificationCompat.Action {
        val replyIntent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_REPLY
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
                if (fromReminder) putExtra(SmsNotificationActionReceiver.EXTRA_FROM_REMINDER, true)
            }
        // RemoteInput заполняет система, поэтому PendingIntent должен быть изменяемым.
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + if (fromReminder) REMINDER_REPLY_OFFSET else 0,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
        val remoteInput =
            RemoteInput
                .Builder(KEY_REPLY_TEXT)
                .setLabel(context.getString(R.string.notification_reply_label))
                .build()
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_reply,
                context.getString(R.string.notification_action_reply),
                pendingIntent,
            ).addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()
    }

    /** Открывает системный диалёр с этим номером; звонок не совершается без пользователя. */
    private fun callAction(
        context: Context,
        address: String,
    ): NotificationCompat.Action {
        val intent =
            Intent(Intent.ACTION_DIAL).apply {
                data = "tel:${Uri.encode(address)}".toUri()
            }
        val pendingIntent =
            PendingIntent.getActivity(
                context,
                CALL_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_call,
                context.getString(R.string.notification_action_call),
                pendingIntent,
            ).build()
    }

    private fun blockAction(
        context: Context,
        threadId: Long,
        address: String,
    ): NotificationCompat.Action {
        val intent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_BLOCK
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + BLOCK_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_block,
                context.getString(R.string.notification_action_block),
                pendingIntent,
            ).build()
    }

    /** Закрывает уведомление и просит напомнить о непрочитанном через час. */
    private fun remindLaterAction(
        context: Context,
        threadId: Long,
        address: String,
    ): NotificationCompat.Action {
        val intent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_SNOOZE_REMINDER
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + REMIND_LATER_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_schedule,
                context.getString(R.string.notification_action_remind_later),
                pendingIntent,
            ).build()
    }

    private fun markReadAction(
        context: Context,
        threadId: Long,
    ): NotificationCompat.Action {
        val intent =
            Intent(context, SmsNotificationActionReceiver::class.java).apply {
                action = SmsNotificationActionReceiver.ACTION_MARK_READ
                putExtra(EXTRA_THREAD_ID, threadId)
            }
        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                threadId.toInt() + MARK_READ_REQUEST_OFFSET,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Action
            .Builder(
                R.drawable.ic_done_all,
                context.getString(R.string.notification_action_mark_read),
                pendingIntent,
            ).build()
    }

    private const val HISTORY_LIMIT = 6
    private const val BUBBLE_HEIGHT_DP = 600
    private const val MARK_READ_REQUEST_OFFSET = 100_000
    private const val REMIND_LATER_REQUEST_OFFSET = 170_000
    private const val BLOCK_REQUEST_OFFSET = 150_000
    private const val CALL_REQUEST_OFFSET = 160_000
}
