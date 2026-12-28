package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.ContactCard
import com.m4isper.messagesapp.domain.model.ContactPhone
import com.m4isper.messagesapp.domain.model.VCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VCardTest {
    private val card =
        ContactCard(
            displayName = "Анна Петрова",
            givenName = "Анна",
            familyName = "Петрова",
            phones = listOf(ContactPhone("+79990001122", "CELL")),
            emails = listOf("anna@example.com"),
            organization = "Example, Inc.",
            note = "День рождения: 1 мая",
        )

    @Test
    fun `card contains name, phones, email and the terminator`() {
        val text = VCard.build(card)
        val expected =
            listOf(
                "BEGIN:VCARD",
                "VERSION:3.0",
                "FN:Анна Петрова",
                "N:Петрова;Анна;;;",
                "TEL;TYPE=CELL:+79990001122",
                "EMAIL;TYPE=INTERNET:anna@example.com",
                "ORG:Example\\, Inc.",
                "NOTE:День рождения: 1 мая",
                "END:VCARD",
            ).joinToString("\r\n", postfix = "\r\n")
        assertEquals(expected, text)
    }

    @Test
    fun `special characters are escaped`() {
        val text =
            VCard.build(
                ContactCard(
                    displayName = "Smith; John, Jr.\nLine\\Two",
                    phones = listOf(ContactPhone("+1 555 0100")),
                ),
            )
        assertTrue(text.contains("FN:Smith\\; John\\, Jr.\\nLine\\\\Two\r\n"), text)
        assertTrue(text.contains("TEL:+1 555 0100\r\n"), text)
        assertTrue(text.lines().none { line -> line.startsWith("N:") }, "empty structured name is omitted: $text")
    }

    @Test
    fun `long lines fold by utf8 octets and unfold back`() {
        val name = "Иван " + "оченьдлинноеимя".repeat(10)
        val text =
            VCard.build(
                ContactCard(
                    displayName = name,
                    phones =
                        listOf(
                            ContactPhone("+79990001122"),
                            ContactPhone("+79990001122"),
                            ContactPhone(" "),
                        ),
                ),
            )
        val lines = text.removeSuffix("\r\n").split("\r\n")
        lines.forEach { line -> assertTrue(line.toByteArray(Charsets.UTF_8).size <= VCard.MAX_LINE_OCTETS, line) }
        val unfolded = text.replace("\r\n ", "").removeSuffix("\r\n").split("\r\n")
        assertTrue(unfolded.contains("FN:$name"), unfolded.toString())
        assertEquals(1, unfolded.count { it.startsWith("TEL") })
    }

    @Test
    fun `file name is sanitized and falls back to phone or contact`() {
        assertEquals(
            "Анна_Петрова_2026.vcf",
            VCard.fileName(ContactCard(displayName = "Анна / Петрова: 2026?")),
        )
        assertEquals(
            "79990001122.vcf",
            VCard.fileName(ContactCard(displayName = "  ", phones = listOf(ContactPhone("+79990001122")))),
        )
        assertEquals("contact.vcf", VCard.fileName(ContactCard(displayName = "<>?")))
    }

    @Test
    fun `vcard is recognized by mime type or vcf file name`() {
        assertTrue(VCard.looksLikeVCard("text/x-vcard"))
        assertTrue(VCard.looksLikeVCard("TEXT/VCARD"))
        assertTrue(VCard.looksLikeVCard("text/directory"))
        assertTrue(VCard.looksLikeVCard("application/vcard"))
        assertTrue(VCard.looksLikeVCard("application/octet-stream", "Anna.VCF"))
        assertFalse(VCard.looksLikeVCard("text/plain", "note.txt"))
        assertFalse(VCard.looksLikeVCard("image/jpeg", "photo.jpg"))
    }
}
