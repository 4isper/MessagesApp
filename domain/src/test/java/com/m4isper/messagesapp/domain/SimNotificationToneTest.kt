package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.notificationToneFor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SimNotificationToneTest {
    private val settings =
        AppSettings(
            simSoundUris = mapOf(1 to "content://sound/sim1", 2 to "content://sound/sim2"),
            simVibrationOff = setOf(2),
        )

    @Test
    fun `sim sound is used when the chat has no custom sound`() {
        val tone = notificationToneFor(settings, subscriptionId = 1, chatSoundUri = null, chatVibrationOff = false)
        assertEquals("content://sound/sim1", tone.soundUri)
        assertTrue(tone.vibrate)
    }

    @Test
    fun `chat custom sound overrides the sim sound`() {
        val tone =
            notificationToneFor(
                settings,
                subscriptionId = 1,
                chatSoundUri = "content://sound/chat",
                chatVibrationOff = false,
            )
        assertEquals("content://sound/chat", tone.soundUri)
    }

    @Test
    fun `sim vibration off disables vibration unless chat overrides`() {
        val tone = notificationToneFor(settings, subscriptionId = 2, chatSoundUri = null, chatVibrationOff = false)
        assertEquals("content://sound/sim2", tone.soundUri)
        assertFalse(tone.vibrate)
    }

    @Test
    fun `chat vibration off disables vibration even on a vibrating sim`() {
        val tone = notificationToneFor(settings, subscriptionId = 1, chatSoundUri = null, chatVibrationOff = true)
        assertFalse(tone.vibrate)
    }

    @Test
    fun `messages without a subscription fall back to defaults`() {
        val tone = notificationToneFor(settings, subscriptionId = null, chatSoundUri = null, chatVibrationOff = false)
        assertNull(tone.soundUri)
        assertTrue(tone.vibrate)
    }
}
