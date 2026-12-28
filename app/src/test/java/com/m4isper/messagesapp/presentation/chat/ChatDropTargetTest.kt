package com.m4isper.messagesapp.presentation.chat

import android.content.ClipData
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatDropTargetTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `uris are extracted and text items and duplicates are skipped`() {
        val clip = ClipData.newUri(context.contentResolver, "files", Uri.parse("content://files/1"))
        clip.addItem(ClipData.Item(Uri.parse("content://files/2")))
        clip.addItem(ClipData.Item("plain text"))
        clip.addItem(ClipData.Item(Uri.parse("content://files/1")))

        assertEquals(
            listOf("content://files/1", "content://files/2"),
            attachmentUrisFrom(clip),
        )
    }

    @Test
    fun `null clip yields no uris`() {
        assertTrue(attachmentUrisFrom(null).isEmpty())
    }

    @Test
    fun `drop accepts uri lists and files but rejects plain text drags`() {
        assertTrue(canAcceptDrop(setOf("text/uri-list")))
        assertTrue(canAcceptDrop(setOf("image/jpeg")))
        assertTrue(canAcceptDrop(setOf("application/pdf")))
        assertTrue(canAcceptDrop(setOf("*/*")))
        assertFalse(canAcceptDrop(setOf("text/plain")))
        assertFalse(canAcceptDrop(setOf("text/html")))
        assertFalse(canAcceptDrop(emptySet()))
    }

    @Test
    fun `dropping uris delivers them once and clears the highlight`() {
        val delivered = mutableListOf<List<String>>()
        val state = AttachmentDropTargetState { uris -> delivered += uris }
        state.setActive(true)
        val clip = ClipData.newUri(context.contentResolver, "files", Uri.parse("content://files/1"))

        assertTrue(state.handleDrop(clip))

        assertFalse(state.isActive)
        assertEquals(listOf(listOf("content://files/1")), delivered)
    }

    @Test
    fun `dropping plain text is rejected and does not reach the composer`() {
        var called = false
        val state = AttachmentDropTargetState { called = true }
        state.setActive(true)

        assertFalse(state.handleDrop(ClipData.newPlainText("text", "hello")))

        assertFalse(called)
        assertFalse(state.isActive)
    }
}
