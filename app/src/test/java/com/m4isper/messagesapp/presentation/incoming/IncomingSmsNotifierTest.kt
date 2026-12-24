package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import com.m4isper.messagesapp.domain.model.Message
import com.m4isper.messagesapp.domain.model.MessageDirection
import com.m4isper.messagesapp.domain.model.MessageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class IncomingSmsNotifierTest {
    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val history =
        listOf(
            Message(
                id = 1L,
                threadId = 5L,
                address = "+79990001122",
                body = "Привет",
                timestampMillis = 1_000L,
                direction = MessageDirection.INCOMING,
                status = MessageStatus.RECEIVED,
                isRead = false,
                senderLabel = "Анна",
            ),
        )

    @Test
    fun `incoming notification carries bubble metadata and a chat shortcut`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notify(threadId = 5L, muted = false, hideContent = false)

        val notification = shadowOf(manager).allNotifications.single()
        assertNotNull(notification.bubbleMetadata)
        assertEquals("chat_5", notification.shortcutId)
    }

    @Test
    fun `bubble intent is mutable for the system while the tap target stays immutable`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notify(threadId = 5L, muted = false, hideContent = false)

        val notification = shadowOf(manager).allNotifications.single()
        val bubbleIntent = requireNotNull(notification.bubbleMetadata?.intent)
        assertTrue(shadowOf(bubbleIntent).flags and PendingIntent.FLAG_MUTABLE != 0)
        assertFalse(shadowOf(bubbleIntent).isImmutable)
        assertTrue(shadowOf(notification.contentIntent).isImmutable)
    }

    @Test
    fun `message channels allow floating bubbles while the muted channel does not`() {
        IncomingSmsNotifier.ensureChannel(context)

        assertTrue(manager.getNotificationChannel(IncomingSmsNotifier.CHANNEL_ID).canBubble())
        assertFalse(manager.getNotificationChannel(IncomingSmsNotifier.CHANNEL_ID_MUTED).canBubble())
    }

    @Test
    fun `muted and hidden notifications are not bubbled`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        notify(threadId = 6L, muted = true, hideContent = false)
        notify(threadId = 7L, muted = false, hideContent = true)

        val muted = shadowOf(manager).getNotification(6)
        val hidden = shadowOf(manager).getNotification(7)
        assertNull(muted.bubbleMetadata)
        assertNull(muted.shortcutId)
        assertNull(hidden.bubbleMetadata)
        assertNull(hidden.shortcutId)
    }

    private fun notify(
        threadId: Long,
        muted: Boolean,
        hideContent: Boolean,
        messages: List<Message> = history,
    ) {
        IncomingSmsNotifier.notifyIncoming(
            context = context,
            threadId = threadId,
            address = "+79990001122",
            contactId = 1L,
            title = "Анна",
            history = messages,
            muted = muted,
            hideContent = hideContent,
            reminderDelayMillis = 0L,
        )
    }

    @Test
    fun `notification number counts unread incoming messages for the launcher badge`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val unread = history.first()
        val messages =
            listOf(
                unread.copy(id = 1L, isRead = false),
                unread.copy(id = 2L, isRead = false),
                unread.copy(id = 3L, isRead = true),
            )

        notify(threadId = 5L, muted = false, hideContent = false, messages = messages)

        val notification = shadowOf(manager).allNotifications.single()
        assertEquals(2, notification.number)
    }
}
