package com.m4isper.messagesapp.presentation.chat.components

import com.m4isper.messagesapp.domain.model.MmsAttachment
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageAttachmentTest {
    @Test
    fun `gallery name keeps a usable original file name`() {
        assertEquals("photo.jpg", galleryFileName(MmsAttachment(1L, "image/jpeg", "photo.jpg")))
        assertEquals("holiday.png", galleryFileName(MmsAttachment(2L, "image/png", "folder/holiday.png")))
    }

    @Test
    fun `gallery name falls back to part id and mime extension`() {
        assertEquals("image_7.jpg", galleryFileName(MmsAttachment(7L, "image/jpeg", "")))
        assertEquals("image_8.png", galleryFileName(MmsAttachment(8L, "image/png", "camera")))
        assertEquals("image_9.webp", galleryFileName(MmsAttachment(9L, "image/webp", " ")))
        assertEquals("image_10.jpg", galleryFileName(MmsAttachment(10L, "application/octet-stream", "")))
    }
}
