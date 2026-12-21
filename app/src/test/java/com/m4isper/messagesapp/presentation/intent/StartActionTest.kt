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
}
