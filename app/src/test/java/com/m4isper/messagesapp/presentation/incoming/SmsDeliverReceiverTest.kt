package com.m4isper.messagesapp.presentation.incoming

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import com.m4isper.messagesapp.MessagesApplication
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.data.flags.SharedPrefsConversationFlagsStore
import com.m4isper.messagesapp.data.forward.SharedPrefsForwardRulesStore
import com.m4isper.messagesapp.data.settings.SharedPrefsSettingsStore
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.domain.model.IncomingSmsPart
import com.m4isper.messagesapp.testing.EmptyMmsProvider
import com.m4isper.messagesapp.testing.FakeSmsProvider
import com.m4isper.messagesapp.testing.TestSmsManagerShadow
import com.m4isper.messagesapp.testing.receiveWithResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/**
 * Входящее SMS через SmsDeliverReceiver: автоответ с текстом из настроек,
 * выключение автоответа по чату и скрытие текста уведомления по чату.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [TestSmsManagerShadow::class])
class SmsDeliverReceiverTest {
    private val application: Application = RuntimeEnvironment.getApplication()
    private val context get() = application
    private val provider = FakeSmsProvider()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val threadId = THREAD_ID
    private val address = ADDRESS
    private val reply = "Я за рулём, отвечу позже"

    @Before
    fun setUp() {
        ShadowContentResolver.registerProviderInternal("sms", provider)
        ShadowContentResolver.registerProviderInternal("mms", EmptyMmsProvider())
        provider.threadFor(address, threadId)
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun enableAutoReply() {
        runBlocking {
            SharedPrefsSettingsStore(context).apply {
                setAutoReplyEnabled(true)
                setAutoReplyText(reply)
                setAutoReplyStart(0)
                setAutoReplyEnd(0)
            }
        }
    }

    private fun deliverIncoming(
        body: String,
        subscriptionId: Int? = 2,
    ) {
        val receiver = SmsDeliverReceiver()
        receiver.receiveWithResult {
            receiver.deliver(
                application as MessagesApplication,
                listOf(
                    IncomingSmsPart(
                        address = address,
                        body = body,
                        timestampMillis = System.currentTimeMillis(),
                        subscriptionId = subscriptionId,
                    ),
                ),
            )
        }
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("condition was not met in time", condition())
    }

    private fun notification(): Notification = requireNotNull(shadowOf(manager).getNotification(threadId.toInt()))

    private fun titleOf(notification: Notification): String =
        notification.extras
            .getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            .orEmpty()

    private fun textOf(notification: Notification): String =
        notification.extras
            .getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()
            .orEmpty()

    @Test
    fun `incoming sms gets auto-reply and a visible notification`() {
        enableAutoReply()

        deliverIncoming("Привет, как дела?")

        waitUntil { provider.insertsWithBody(reply).isNotEmpty() }
        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        val sent = provider.insertsWithBody(reply).single()
        assertEquals(address, sent.getAsString("address"))
        assertEquals(threadId, sent.getAsLong("thread_id"))
        val notification = notification()
        assertFalse(titleOf(notification) == context.getString(R.string.notification_hidden_title))
        assertFalse(textOf(notification) == context.getString(R.string.notification_hidden_text))
        assertNotNull("visible chat notification should carry bubble metadata", notification.bubbleMetadata)
    }

    @Test
    fun `per-chat auto-reply switch disables the reply`() {
        enableAutoReply()
        runBlocking { SharedPrefsConversationFlagsStore(context).setAutoReply(threadId, enabled = false) }

        deliverIncoming("Привет")

        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        assertTrue(provider.insertsWithBody(reply).isEmpty())
        assertTrue(provider.inserts.size == 1)
    }

    @Test
    fun `contacts only auto-reply skips unknown sender`() {
        enableAutoReply()
        runBlocking { SharedPrefsSettingsStore(context).setAutoReplyContactsOnly(true) }

        deliverIncoming("Привет")

        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        assertTrue(provider.insertsWithBody(reply).isEmpty())
        assertEquals(1, provider.inserts.size)
    }

    @Test
    fun `per-chat auto-reply text overrides the global reply`() {
        enableAutoReply()
        runBlocking { SharedPrefsConversationFlagsStore(context).setAutoReplyText(threadId, "Свой ответ") }

        deliverIncoming("Привет")

        waitUntil { provider.insertsWithBody("Свой ответ").isNotEmpty() }
        assertTrue(provider.insertsWithBody(reply).isEmpty())
    }

    @Test
    fun `quiet hours send pinned chat through the normal channel`() {
        runBlocking {
            val now = java.time.ZonedDateTime.now()
            val start = now.hour * 60 + now.minute
            SharedPrefsSettingsStore(context).apply {
                setQuietHoursEnabled(true)
                setQuietHoursStart(start)
                setQuietHoursEnd((start + 2) % 1440)
                setQuietHoursSkipImportant(true)
            }
            SharedPrefsConversationFlagsStore(context).setPinned(threadId, true)
        }

        deliverIncoming("Привет")

        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        assertEquals(IncomingSmsNotifier.CHANNEL_ID, notification().channelId)
    }

    @Test
    fun `per-chat hidden preview replaces notification content`() {
        runBlocking { SharedPrefsConversationFlagsStore(context).setHidePreview(threadId, hidden = true) }

        deliverIncoming("Секретный код 777")

        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        val notification = notification()
        assertEquals(context.getString(R.string.notification_hidden_title), titleOf(notification))
        assertEquals(context.getString(R.string.notification_hidden_text), textOf(notification))
        assertNull(notification.bubbleMetadata)
        assertFalse(notification.extras.containsKey(Notification.EXTRA_MESSAGES))
    }

    @Test
    fun `hidden preview from another chat does not hide this conversation`() {
        runBlocking { SharedPrefsConversationFlagsStore(context).setHidePreview(threadId + 1, hidden = true) }

        deliverIncoming("Обычное сообщение")

        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        val notification = notification()
        assertFalse(titleOf(notification) == context.getString(R.string.notification_hidden_title))
        assertFalse(textOf(notification) == context.getString(R.string.notification_hidden_text))
        assertNotNull(notification.bubbleMetadata)
    }

    @Test
    fun `forwarding rule sends incoming sms to the target number`() {
        runBlocking {
            SharedPrefsForwardRulesStore(context).setRules(
                ForwardRules(listOf(ForwardRule(id = "r1", sourcePattern = "+7999*", target = FORWARD_TARGET))),
            )
        }

        deliverIncoming("Код 1234", subscriptionId = 2)

        waitUntil { provider.inserts.any { values -> values.getAsString("address") == FORWARD_TARGET } }
        val forwarded = provider.inserts.first { values -> values.getAsString("address") == FORWARD_TARGET }
        assertEquals("Код 1234", forwarded.getAsString("body"))
    }

    @Test
    fun `forwarding rule never sends the message back to its sender`() {
        runBlocking {
            SharedPrefsForwardRulesStore(context).setRules(
                ForwardRules(listOf(ForwardRule(id = "r1", sourcePattern = "+7999*", target = address))),
            )
        }

        deliverIncoming("Привет")

        waitUntil { shadowOf(manager).getNotification(threadId.toInt()) != null }
        assertEquals(1, provider.inserts.count { values -> values.getAsString("address") == address })
    }

    private companion object {
        const val THREAD_ID = 4L
        const val ADDRESS = "+79990003344"
        const val FORWARD_TARGET = "+79990005555"
    }
}
