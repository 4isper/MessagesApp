package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.conversations.simKey
import com.m4isper.messagesapp.domain.model.SimInfo
import com.m4isper.messagesapp.domain.sim.resolveDefaultSim
import com.m4isper.messagesapp.domain.sim.resolveEffectiveSim
import com.m4isper.messagesapp.domain.sim.resolveSimChoice
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SimSelectionTest {
    private val sims =
        listOf(
            SimInfo(subscriptionId = 1, displayName = "Личная", carrierName = "MTS"),
            SimInfo(subscriptionId = 2, displayName = "", carrierName = "Beeline"),
        )

    @Test
    fun `chosen sim stays when it is still active`() {
        assertEquals(2, resolveSimChoice(2, sims))
    }

    @Test
    fun `removed sim falls back to default`() {
        assertNull(resolveSimChoice(9, sims))
    }

    @Test
    fun `no choice means default sim`() {
        assertNull(resolveSimChoice(null, sims))
    }

    @Test
    fun `sim label falls back to carrier name`() {
        assertEquals("Личная", sims[0].label)
        assertEquals("Beeline", sims[1].label)
    }

    @Test
    fun `effective sim prefers thread choice over app default`() {
        assertEquals(1, resolveEffectiveSim(threadChoice = 1, appDefault = 2, sims = sims))
    }

    @Test
    fun `effective sim falls back to app default when thread has no choice`() {
        assertEquals(2, resolveEffectiveSim(threadChoice = null, appDefault = 2, sims = sims))
    }

    @Test
    fun `effective sim falls back to system default when app default is gone`() {
        assertNull(resolveEffectiveSim(threadChoice = 9, appDefault = 8, sims = sims))
    }

    @Test
    fun `sim choice key matches draft key for thread and address`() {
        assertEquals("thread:5", simKey(threadId = 5L, address = "+79990001122"))
        assertEquals("address:+79990001122", simKey(threadId = null, address = " +79990001122 "))
    }

    @Test
    fun `default sim prefers app setting over system default`() {
        assertEquals(1, resolveDefaultSim(appDefault = 1, systemDefault = 2, sims = sims))
    }

    @Test
    fun `default sim falls back to system default when app default is unset`() {
        assertEquals(2, resolveDefaultSim(appDefault = null, systemDefault = 2, sims = sims))
    }

    @Test
    fun `default sim ignores inactive selections`() {
        assertNull(resolveDefaultSim(appDefault = 8, systemDefault = 9, sims = sims))
    }
}
