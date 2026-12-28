package com.m4isper.messagesapp.presentation.storage

import java.util.Locale

/** Человекочитаемый размер данных: байты, КБ или МБ с одним знаком после запятой. */
internal fun formatStorageSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= MEGABYTE -> String.format(Locale.ROOT, "%.1f MB", safe / MEGABYTE.toDouble())
        safe >= KILOBYTE -> String.format(Locale.ROOT, "%.1f KB", safe / KILOBYTE.toDouble())
        else -> "$safe B"
    }
}

private const val KILOBYTE = 1024L
private const val MEGABYTE = 1024L * 1024L
