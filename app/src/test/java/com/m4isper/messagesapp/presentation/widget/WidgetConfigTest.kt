package com.m4isper.messagesapp.presentation.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class WidgetConfigTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `pinned thread is stored per widget instance`() {
        WidgetConfig.setPinnedThreadId(context, appWidgetId = 3, threadId = 11L)
        WidgetConfig.setPinnedThreadId(context, appWidgetId = 4, threadId = null)

        assertEquals(11L, WidgetConfig.pinnedThreadId(context, 3))
        assertNull(WidgetConfig.pinnedThreadId(context, 4))
        assertNull(WidgetConfig.pinnedThreadId(context, 99))
    }

    @Test
    fun `clearing a pin returns the widget to recent conversations`() {
        WidgetConfig.setPinnedThreadId(context, appWidgetId = 5, threadId = 20L)
        WidgetConfig.setPinnedThreadId(context, appWidgetId = 5, threadId = null)

        assertNull(WidgetConfig.pinnedThreadId(context, 5))
    }
}
