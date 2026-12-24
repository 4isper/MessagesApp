package com.m4isper.messagesapp.presentation.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatLockSessionTest {
    @Test
    fun `unlock opens only the chosen thread until the session is cleared`() {
        val session = ChatLockSession()
        session.unlock(7L)

        assertTrue(session.isUnlocked(7L))
        assertFalse(session.isUnlocked(8L))

        session.clear()
        assertFalse(session.isUnlocked(7L))
        assertFalse(session.lockedListUnlocked.value)
    }

    @Test
    fun `unlocking the locked list opens every locked chat`() {
        val session = ChatLockSession()
        session.unlockLockedList()

        assertTrue(session.lockedListUnlocked.value)
        assertTrue(session.isUnlocked(42L))
    }
}
