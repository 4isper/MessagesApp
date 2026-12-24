package com.m4isper.messagesapp.presentation.widget

import com.m4isper.messagesapp.presentation.intent.ACTION_NEW_MESSAGE
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetIntentsTest {
    @Test
    fun `widget new message action opens MainActivity with the new message action`() {
        val intent = newMessageIntent("com.m4isper.messagesapp")

        assertEquals(
            "com.m4isper.messagesapp/.MainActivity",
            intent.component?.flattenToShortString(),
        )
        assertEquals(ACTION_NEW_MESSAGE, intent.action)
    }
}
