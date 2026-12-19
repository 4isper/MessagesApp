package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.sameAddress
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PhoneAddressesTest {
    @Test
    fun `ignores spaces brackets and dashes`() {
        assertTrue(sameAddress("+7 (999) 000-00-01", "+79990000001"))
    }

    @Test
    fun `treats plus seven and eight prefixes as the same number`() {
        assertTrue(sameAddress("+79990001122", "89990001122"))
    }

    @Test
    fun `different numbers do not match`() {
        assertFalse(sameAddress("+79990001122", "+79990001123"))
    }

    @Test
    fun `short numbers match only exactly`() {
        assertTrue(sameAddress("900", "900"))
        assertFalse(sameAddress("900", "1900"))
    }

    @Test
    fun `blank and non digit addresses never match`() {
        assertFalse(sameAddress("", "+79990001122"))
        assertFalse(sameAddress("unknown", "unknown"))
    }
}
