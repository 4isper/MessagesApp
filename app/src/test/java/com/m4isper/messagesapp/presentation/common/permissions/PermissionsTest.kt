package com.m4isper.messagesapp.presentation.common.permissions

import android.os.Build
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PermissionsTest {
    @Test
    fun `android 12 has no restricted settings so the hint stays hidden`() {
        assertFalse(shouldExplainRestrictedSettings(Build.VERSION_CODES.S_V2, null, isSystemApp = false))
    }

    @Test
    fun `sideloaded app on android 13 and newer gets the hint`() {
        assertTrue(shouldExplainRestrictedSettings(Build.VERSION_CODES.TIRAMISU, null, isSystemApp = false))
        assertTrue(
            shouldExplainRestrictedSettings(
                Build.VERSION_CODES.TIRAMISU,
                "com.android.chrome",
                isSystemApp = false,
            ),
        )
    }

    @Test
    fun `install from a trusted store skips the hint`() {
        assertFalse(
            shouldExplainRestrictedSettings(
                Build.VERSION_CODES.TIRAMISU,
                "com.android.vending",
                isSystemApp = false,
            ),
        )
        assertFalse(
            shouldExplainRestrictedSettings(
                Build.VERSION_CODES.TIRAMISU,
                "com.sec.android.app.samsungapps",
                isSystemApp = false,
            ),
        )
    }

    @Test
    fun `preinstalled system app skips the hint`() {
        assertFalse(shouldExplainRestrictedSettings(Build.VERSION_CODES.TIRAMISU, null, isSystemApp = true))
    }
}
