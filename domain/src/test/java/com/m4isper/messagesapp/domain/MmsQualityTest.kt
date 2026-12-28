package com.m4isper.messagesapp.domain

import com.m4isper.messagesapp.domain.model.AppSettings
import com.m4isper.messagesapp.domain.model.MmsQuality
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MmsQualityTest {
    @Test
    fun `presets trade resolution and jpeg quality in order`() {
        assertEquals(MmsQuality.entries.sortedBy { it.maxDimension }, MmsQuality.entries)
        assertTrue(MmsQuality.ECONOMY.maxDimension < MmsQuality.STANDARD.maxDimension)
        assertTrue(MmsQuality.STANDARD.maxDimension < MmsQuality.HIGH.maxDimension)
        assertTrue(MmsQuality.ECONOMY.jpegQuality < MmsQuality.STANDARD.jpegQuality)
        assertTrue(MmsQuality.STANDARD.jpegQuality < MmsQuality.HIGH.jpegQuality)
    }

    @Test
    fun `unknown stored name falls back to standard and settings default to it`() {
        assertEquals(MmsQuality.STANDARD, MmsQuality.fromName(null))
        assertEquals(MmsQuality.STANDARD, MmsQuality.fromName("ULTRA"))
        assertEquals(MmsQuality.HIGH, MmsQuality.fromName("HIGH"))
        assertEquals(MmsQuality.STANDARD, AppSettings().mmsQuality)
    }
}
