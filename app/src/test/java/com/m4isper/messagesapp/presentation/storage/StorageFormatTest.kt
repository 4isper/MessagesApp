package com.m4isper.messagesapp.presentation.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageFormatTest {
    @Test
    fun `storage sizes format bytes kilobytes and megabytes`() {
        assertEquals("0 B", formatStorageSize(0L))
        assertEquals("0 B", formatStorageSize(-10L))
        assertEquals("1023 B", formatStorageSize(1023L))
        assertEquals("1.0 KB", formatStorageSize(1024L))
        assertEquals("1.5 KB", formatStorageSize(1536L))
        assertEquals("1.0 MB", formatStorageSize(1024L * 1024L))
        assertEquals("2.5 MB", formatStorageSize(1024L * 1024L * 5 / 2))
    }
}
