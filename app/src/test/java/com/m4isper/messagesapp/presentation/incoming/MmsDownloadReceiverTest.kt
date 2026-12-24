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
import com.m4isper.messagesapp.domain.model.DownloadedMms
import com.m4isper.messagesapp.domain.model.ForwardRule
import com.m4isper.messagesapp.domain.model.ForwardRules
import com.m4isper.messagesapp.testing.EmptyMmsProvider
import com.m4isper.messagesapp.testing.FakeSmsProvider
import com.m4isper.messagesapp.testing.TestSmsManagerShadow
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
 * Обработка сохранённой MMS в MmsDownloadReceiver: автоответ на MMS с той же SIM,
 * выключение автоответа по чату и скрытие превью уведомления по чату.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [TestSmsManagerShadow::class])
class MmsDownloadReceiverTest {
    private val application: Application = RuntimeEnvironment.getApplication()
    private val context get() = application
    private val provider = FakeSmsProvider()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val threadId = THREAD_ID
    private val address = SENDER
    private val reply = "Автоответ на MMS"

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

    private fun incomingMms(): DownloadedMms =
        DownloadedMms(
            mmsId = 501L,
            threadId = threadId,
            sender = address,
            subject = "Тема",
            body = "Текст MMS",
            subscriptionId = 2,
        )

    private fun storeMms() {
        runBlocking {
            MmsDownloadReceiver().onStored(application as MessagesApplication, incomingMms())
        }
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
    fun `incoming mms gets auto-reply and a visible notification`() {
        enableAutoReply()

        storeMms()

        val sent = provider.insertsWithBody(reply).single()
        assertEquals(address, sent.getAsString("address"))
        assertEquals(threadId, sent.getAsLong("thread_id"))
        val notification = notification()
        assertFalse(titleOf(notification) == context.getString(R.string.notification_hidden_title))
        assertFalse(textOf(notification) == context.getString(R.string.notification_hidden_text))
        assertNotNull(notification.bubbleMetadata)
    }

    @Test
    fun `per-chat auto-reply switch disables the reply to mms`() {
        enableAutoReply()
        runBlocking { SharedPrefsConversationFlagsStore(context).setAutoReply(threadId, enabled = false) }

        storeMms()

        assertTrue(provider.insertsWithBody(reply).isEmpty())
        assertNotNull(shadowOf(manager).getNotification(threadId.toInt()))
    }

    @Test
    fun `per-chat hidden preview hides mms notification content`() {
        runBlocking { SharedPrefsConversationFlagsStore(context).setHidePreview(threadId, hidden = true) }

        storeMms()

        val notification = notification()
        assertEquals(context.getString(R.string.notification_hidden_title), titleOf(notification))
        assertEquals(context.getString(R.string.notification_hidden_text), textOf(notification))
        assertNull(notification.bubbleMetadata)
        assertFalse(notification.extras.containsKey(Notification.EXTRA_MESSAGES))
    }

    @Test
    fun `forwarding rule sends incoming mms text to the target number`() {
        runBlocking {
            SharedPrefsForwardRulesStore(context).setRules(
                ForwardRules(listOf(ForwardRule(id = "r1", keyword = "Текст", target = FORWARD_TARGET))),
            )
        }

        storeMms()

        val forwarded = provider.inserts.first { values -> values.getAsString("address") == FORWARD_TARGET }
        assertEquals("Тема\nТекст MMS", forwarded.getAsString("body"))
    }

    private companion object {
        const val THREAD_ID = 4L
        const val SENDER = "+79990003344"
        const val FORWARD_TARGET = "+79990005555"
    }
}
