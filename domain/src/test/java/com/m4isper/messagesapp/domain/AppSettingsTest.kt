package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.SwipeAction
import com.m4isper.messagesapp.domain.model.ThemeMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppSettingsTest {
    @Test
    fun `system theme follows the system setting`() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemDark = false))
    }

    @Test
    fun `explicit theme ignores the system setting`() {
        assertTrue(ThemeMode.DARK.isDark(systemDark = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemDark = true))
    }

    @Test
    fun `defaults keep the app behaving as without settings`() {
        val settings = AppSettings()
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertTrue(settings.dynamicColor)
        assertTrue(settings.notificationsEnabled)
        assertNull(settings.defaultSimId)
        assertEquals("", settings.appLanguage)
        assertEquals(SwipeAction.ARCHIVE, settings.swipeStartAction)
        assertEquals(SwipeAction.DELETE, settings.swipeEndAction)
    }
}
