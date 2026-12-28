package com.m4isper.messagesapp.data.testing

import org.junit.Assert.assertTrue

/** Ждёт выполнения условия: коллекторы на IO-диспетчере не гарантируют порядок в тесте. */
fun awaitTrue(
    timeoutMillis: Long = 5_000L,
    condition: () -> Boolean,
) {
    val deadline = System.currentTimeMillis() + timeoutMillis
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return
        Thread.sleep(POLL_MILLIS)
    }
    assertTrue("Condition was not met in $timeoutMillis ms", condition())
}

private const val POLL_MILLIS = 10L
