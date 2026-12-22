package com.m4isper.messagesapp.data.mms

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Random

/**
 * Детерминированный фаззер MMS PDU: мутирует валидные PDU и случайные байты и
 * проверяет, что разбор не бросает исключений, не зависает и возвращает только
 * согласованные доменные модели. Число итераций задаётся системным свойством
 * `mms.fuzz.iterations` (по умолчанию 2000), зерно фиксировано для воспроизводимости.
 */
@RunWith(RobolectricTestRunner::class)
class MmsPduFuzzTest {
    private val context = RuntimeEnvironment.getApplication()
    private val codec = MmsPduCodec()
    private val seeds: List<ByteArray> =
        listOf(
            MmsFixtures.notificationPdu(context),
            MmsFixtures.retrievedPdu(context),
            MmsFixtures.retrievedPdu(context, withImage = false),
            MmsFixtures.deliveryReportPdu(context),
            MmsFixtures.readReportPdu(context),
        )

    @Test(timeout = FUZZ_TIMEOUT_MS)
    fun `mutated and random pdus never break the codec`() {
        val iterations =
            System
                .getProperty("mms.fuzz.iterations")
                ?.toIntOrNull()
                ?.coerceIn(1, MAX_ITERATIONS)
                ?: DEFAULT_ITERATIONS
        val random = Random(SEED)
        repeat(iterations) { index ->
            val pdu = nextInput(random)
            val failure =
                runCatching {
                    checkNotification(codec.parseNotification(pdu))
                    checkRetrieved(codec.parseRetrieved(pdu))
                    checkReport(codec.parseReport(pdu))
                }.exceptionOrNull()
            if (failure != null) {
                throw AssertionError(
                    "PDU #$index (${pdu.size} bytes) broke the codec: " +
                        "${failure::class.java.simpleName}: ${failure.message}\n${pdu.toHex()}",
                    failure,
                )
            }
        }
    }

    @Test
    fun `valid fixtures still parse into domain models`() {
        assertNotNull(codec.parseNotification(seeds[0]))
        assertNotNull(codec.parseRetrieved(seeds[1]))
        assertNotNull(codec.parseRetrieved(seeds[2]))
        assertNotNull(codec.parseReport(seeds[3]))
        assertNotNull(codec.parseReport(seeds[4]))
        assertNull(codec.parseRetrieved(seeds[0]))
        assertNull(codec.parseNotification(seeds[1]))
    }

    private fun checkNotification(notification: com.m4isper.messagesapp.domain.model.MmsNotification?) {
        if (notification == null) return
        assertTrue(notification.locationUrl.isNotBlank())
        assertTrue(notification.messageSizeBytes >= 0)
        assertTrue(notification.expiresAtMillis == null || notification.expiresAtMillis!! > 0)
    }

    private fun checkRetrieved(mms: com.m4isper.messagesapp.domain.model.RetrievedMms?) {
        if (mms == null) return
        assertTrue(mms.dateSeconds >= 0)
        mms.parts.forEach { part -> assertTrue(part.contentType.isNotBlank()) }
    }

    private fun checkReport(report: com.m4isper.messagesapp.domain.model.MmsReport?) {
        if (report == null) return
        assertTrue(report.messageId.isNotBlank())
        assertTrue(report.dateSeconds >= 0)
    }

    private fun nextInput(random: Random): ByteArray {
        if (random.nextInt(RANDOM_INPUT_ONE_IN) == 0) {
            return randomBytes(random, random.nextInt(1, MAX_PDU_BYTES))
        }
        var bytes = seeds[random.nextInt(seeds.size)].copyOf()
        repeat(random.nextInt(1, MAX_MUTATIONS + 1)) { bytes = mutate(bytes, random) }
        return if (bytes.size > MAX_PDU_BYTES) bytes.copyOf(MAX_PDU_BYTES) else bytes
    }

    private fun mutate(
        bytes: ByteArray,
        random: Random,
    ): ByteArray {
        if (bytes.isEmpty()) return randomBytes(random, random.nextInt(1, 16))
        return when (random.nextInt(MUTATION_KINDS)) {
            0 -> flipBit(bytes, random)
            1 -> setByte(bytes, random)
            2 -> bytes.copyOf(random.nextInt(bytes.size + 1))
            3 -> deleteRange(bytes, random)
            4 -> insertBytes(bytes, random)
            5 -> fillRange(bytes, random, 0)
            6 -> fillRange(bytes, random, 0xFF)
            else -> splice(bytes, random)
        }
    }

    private fun flipBit(
        bytes: ByteArray,
        random: Random,
    ): ByteArray =
        bytes.copyOf().also { copy ->
            val index = random.nextInt(copy.size)
            copy[index] = (copy[index].toInt() xor (1 shl random.nextInt(8))).toByte()
        }

    private fun setByte(
        bytes: ByteArray,
        random: Random,
    ): ByteArray =
        bytes.copyOf().also { copy ->
            copy[random.nextInt(copy.size)] = random.nextInt(256).toByte()
        }

    private fun deleteRange(
        bytes: ByteArray,
        random: Random,
    ): ByteArray {
        val start = random.nextInt(bytes.size)
        val end = (start + random.nextInt(1, 17)).coerceAtMost(bytes.size)
        return bytes.copyOfRange(0, start) + bytes.copyOfRange(end, bytes.size)
    }

    private fun insertBytes(
        bytes: ByteArray,
        random: Random,
    ): ByteArray {
        val at = random.nextInt(bytes.size + 1)
        val inserted = randomBytes(random, random.nextInt(1, 17))
        return bytes.copyOfRange(0, at) + inserted + bytes.copyOfRange(at, bytes.size)
    }

    private fun fillRange(
        bytes: ByteArray,
        random: Random,
        value: Int,
    ): ByteArray =
        bytes.copyOf().also { copy ->
            val start = random.nextInt(copy.size)
            val end = (start + random.nextInt(1, 9)).coerceAtMost(copy.size)
            for (index in start until end) copy[index] = value.toByte()
        }

    private fun splice(
        bytes: ByteArray,
        random: Random,
    ): ByteArray {
        val other = seeds[random.nextInt(seeds.size)]
        val cut = random.nextInt(bytes.size + 1)
        val otherCut = random.nextInt(other.size + 1)
        return bytes.copyOfRange(0, cut) + other.copyOfRange(otherCut, other.size)
    }

    private fun randomBytes(
        random: Random,
        size: Int,
    ): ByteArray = ByteArray(size) { random.nextInt(256).toByte() }

    private fun ByteArray.toHex(): String {
        val shown = take(MAX_HEX_BYTES).joinToString("") { "%02x".format(it) }
        return if (size > MAX_HEX_BYTES) "$shown…" else shown
    }

    private companion object {
        const val SEED = 20261222L
        const val DEFAULT_ITERATIONS = 2000
        const val MAX_ITERATIONS = 100_000
        const val FUZZ_TIMEOUT_MS = 120_000L
        const val RANDOM_INPUT_ONE_IN = 10
        const val MAX_PDU_BYTES = 4096
        const val MAX_MUTATIONS = 8
        const val MUTATION_KINDS = 8
        const val MAX_HEX_BYTES = 256
    }
}
