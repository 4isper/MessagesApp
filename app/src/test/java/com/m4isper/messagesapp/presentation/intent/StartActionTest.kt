package com.m4isper.messagesapp.presentation.intent

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StartActionTest {
    @Test
    fun `share plain text opens new message with the text`() {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "  Текст для отправки  ")
            }

        assertEquals(StartAction.ShareText("Текст для отправки"), startActionOf(intent))
    }

    @Test
    fun `direct share shortcut opens that chat with the shared text prefilled`() {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "  Привет из другого приложения  ")
                putExtra("android.intent.extra.shortcut.ID", "chat_42")
            }

        assertEquals(
            StartAction.OpenChat(threadId = 42L, prefill = "Привет из другого приложения"),
            startActionOf(intent),
        )
    }

    @Test
    fun `direct share shortcut with blank text still opens the chat`() {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "   ")
                putExtra("android.intent.extra.shortcut.ID", "chat_42")
            }

        assertEquals(StartAction.OpenChat(threadId = 42L, prefill = null), startActionOf(intent))
    }

    @Test
    fun `unknown shortcut id falls back to sharing into a new message`() {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Текст")
                putExtra("android.intent.extra.shortcut.ID", "other_7")
            }

        assertEquals(StartAction.ShareText("Текст"), startActionOf(intent))
    }

    @Test
    fun `blank or non plain text shares are ignored`() {
        assertEquals(
            StartAction.List,
            startActionOf(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "   ")
                },
            ),
        )
        assertEquals(
            StartAction.List,
            startActionOf(
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_TEXT, "x")
                },
            ),
        )
    }

    @Test
    fun `sendto with sms body prefills the new chat`() {
        val intent =
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:+79990001122")).apply {
                putExtra("sms_body", " Заготовленный текст ")
            }

        val action = startActionOf(intent)

        assertTrue(action is StartAction.OpenChat)
        action as StartAction.OpenChat
        assertEquals("+79990001122", action.address)
        assertEquals("Заготовленный текст", action.prefill)
    }

    @Test
    fun `sendto without body leaves prefill empty`() {
        val action = startActionOf(Intent(Intent.ACTION_SENDTO, Uri.parse("sms:+79990001122")))

        assertTrue(action is StartAction.OpenChat)
        assertEquals(null, (action as StartAction.OpenChat).prefill)
    }

    @Test
    fun `starred static shortcut opens the starred screen`() {
        val intent = Intent(ACTION_SHOW_STARRED)

        assertEquals(StartAction.Starred, startActionOf(intent))
    }

    @Test
    fun `backup reminder opens storage settings`() {
        assertEquals(StartAction.Storage, startActionOf(Intent(ACTION_SHOW_STORAGE)))
    }
}
