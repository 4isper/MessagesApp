package com.m4isper.messagesapp.presentation.common.links

import org.junit.Assert.assertEquals
import org.junit.Test

class ExternalLinksTest {
    @Test
    fun `website without scheme gets https`() {
        assertEquals("https://4isper.com", normalizeWebsiteUrl("4isper.com"))
    }

    @Test
    fun `website with scheme is kept as is`() {
        assertEquals("http://4isper.com", normalizeWebsiteUrl("http://4isper.com"))
        assertEquals(
            "https://github.com/4isper/MessagesApp",
            normalizeWebsiteUrl("https://github.com/4isper/MessagesApp"),
        )
    }
}
