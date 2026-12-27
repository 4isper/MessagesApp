package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.MmsAttachment
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MmsAttachmentTest {
    @Test
    fun `received vcard parts are recognized as contacts`() {
        assertTrue(MmsAttachment(partId = 1L, contentType = "text/x-vcard", fileName = "Anna.vcf").isVCard)
        assertTrue(MmsAttachment(partId = 2L, contentType = "text/vcard").isVCard)
        assertTrue(
            MmsAttachment(partId = 3L, contentType = "application/octet-stream", fileName = "contact.vcf").isVCard,
        )
        assertFalse(MmsAttachment(partId = 4L, contentType = "text/plain", fileName = "note.txt").isVCard)
    }

    @Test
    fun `vcard is not treated as an image or audio`() {
        val vcard = MmsAttachment(partId = 5L, contentType = "text/x-vcard", fileName = "Anna.vcf")

        assertFalse(vcard.isImage)
        assertFalse(vcard.isAudio)
    }
}
