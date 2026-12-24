package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.filterPhoneContacts
import com.m4isper.messagesapp.domain.model.PhoneContact
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PhoneContactsTest {
    private val contacts =
        listOf(
            PhoneContact(1L, "Анна", "+7 (999) 000-11-22"),
            PhoneContact(2L, "Борис", "+7 999 333-44-55"),
            PhoneContact(3L, "anna work", "+44 20 7946 0958"),
        )

    @Test
    fun `blank query returns every contact`() {
        assertEquals(contacts, filterPhoneContacts(contacts, "   "))
    }

    @Test
    fun `query matches display name ignoring case`() {
        assertEquals(listOf(contacts[0]), filterPhoneContacts(contacts, "АНН"))
        assertEquals(listOf(contacts[2]), filterPhoneContacts(contacts, "ANNA"))
    }

    @Test
    fun `query matches phone digits regardless of formatting`() {
        assertEquals(listOf(contacts[0]), filterPhoneContacts(contacts, "9990001122"))
        assertEquals(listOf(contacts[1]), filterPhoneContacts(contacts, "+7 999 333"))
    }

    @Test
    fun `non matching query returns empty list`() {
        assertEquals(emptyList<PhoneContact>(), filterPhoneContacts(contacts, "Виктор"))
        assertEquals(emptyList<PhoneContact>(), filterPhoneContacts(contacts, "0000"))
    }
}
