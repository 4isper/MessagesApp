package com.m4isper.messagesapp.domain.sms

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SmsSegmentsTest {
    @Test
    fun `empty text takes no parts`() {
        assertEquals(SmsSegments.EMPTY, smsSegmentsOf(""))
    }

    @Test
    fun `gsm7 alphabet has 127 basic characters plus escape code`() {
        val basic = GSM7_BASIC.joinToString("")
        assertEquals(127, basic.length)
        assertEquals(127, GSM7_BASIC.size)
        assertEquals(10, GSM7_EXTENSION.size)
    }

    @Test
    fun `single ascii sms shows remaining characters`() {
        val result = smsSegmentsOf("Hello")
        assertEquals(SmsEncoding.GSM7, result.encoding)
        assertEquals(1, result.parts)
        assertEquals(155, result.remainingInLastPart)
    }

    @Test
    fun `exactly 160 gsm7 septets fit one part`() {
        val result = smsSegmentsOf("a".repeat(160))
        assertEquals(1, result.parts)
        assertEquals(0, result.remainingInLastPart)
    }

    @Test
    fun `161 ascii characters split into two parts`() {
        val result = smsSegmentsOf("a".repeat(161))
        assertEquals(SmsEncoding.GSM7, result.encoding)
        assertEquals(2, result.parts)
        assertEquals(145, result.remainingInLastPart)
    }

    @Test
    fun `multipart gsm7 capacity is 153 septets per part`() {
        val twoFull = smsSegmentsOf("a".repeat(306))
        assertEquals(2, twoFull.parts)
        assertEquals(0, twoFull.remainingInLastPart)
        val three = smsSegmentsOf("a".repeat(307))
        assertEquals(3, three.parts)
        assertEquals(152, three.remainingInLastPart)
    }

    @Test
    fun `extension characters consume two septets`() {
        val single = smsSegmentsOf("{" + "a".repeat(156) + "}")
        assertEquals(SmsEncoding.GSM7, single.encoding)
        assertEquals(1, single.parts)
        assertEquals(0, single.remainingInLastPart)

        // 159 ASCII + € (2 septets) = 161 septets: одна часть уже не влезает.
        val broken = smsSegmentsOf("a".repeat(159) + "€")
        assertEquals(2, broken.parts)
        assertEquals(145, broken.remainingInLastPart)
    }

    @Test
    fun `euro and other extension characters keep gsm7 encoding`() {
        val result = smsSegmentsOf("€^[]{}\\|~")
        assertEquals(SmsEncoding.GSM7, result.encoding)
        assertEquals(1, result.parts)
        assertEquals(160 - 18, result.remainingInLastPart)
    }

    @Test
    fun `cyrillic switches whole message to ucs2`() {
        val result = smsSegmentsOf("Привет")
        assertEquals(SmsEncoding.UCS2, result.encoding)
        assertEquals(1, result.parts)
        assertEquals(64, result.remainingInLastPart)
    }

    @Test
    fun `one non gsm7 character makes the whole text ucs2`() {
        // 70 GSМ-7 символов + один вне таблицы = 71 UTF-16 unit → 2 части UCS-2.
        val result = smsSegmentsOf("a".repeat(70) + "ж")
        assertEquals(SmsEncoding.UCS2, result.encoding)
        assertEquals(2, result.parts)
        assertEquals(63, result.remainingInLastPart)
    }

    @Test
    fun `ucs2 single and multipart limits`() {
        val seventy = smsSegmentsOf("ж".repeat(70))
        assertEquals(1, seventy.parts)
        assertEquals(0, seventy.remainingInLastPart)

        val seventyOne = smsSegmentsOf("ж".repeat(71))
        assertEquals(2, seventyOne.parts)
        assertEquals(63, seventyOne.remainingInLastPart)

        val hundredThirtyFour = smsSegmentsOf("ж".repeat(134))
        assertEquals(2, hundredThirtyFour.parts)
        assertEquals(0, hundredThirtyFour.remainingInLastPart)

        val hundredThirtyFive = smsSegmentsOf("ж".repeat(135))
        assertEquals(3, hundredThirtyFive.parts)
        assertEquals(66, hundredThirtyFive.remainingInLastPart)
    }

    @Test
    fun `emoji counts as two ucs2 units`() {
        val one = smsSegmentsOf("😀")
        assertEquals(SmsEncoding.UCS2, one.encoding)
        assertEquals(1, one.parts)
        assertEquals(68, one.remainingInLastPart)

        val thirtySix = smsSegmentsOf("😀".repeat(36))
        assertEquals(2, thirtySix.parts)
        assertEquals(62, thirtySix.remainingInLastPart)
    }

    @Test
    fun `gsm7 special characters pound and newline stay single septet`() {
        val result = smsSegmentsOf("£\n\r")

        assertEquals(SmsEncoding.GSM7, result.encoding)
        assertEquals(157, result.remainingInLastPart)
    }
}
