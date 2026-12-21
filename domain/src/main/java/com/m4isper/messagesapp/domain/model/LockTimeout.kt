package com.m4isper.messagesapp.domain.model

/** Через сколько после ухода в фон замок приложения запирается снова. */
object LockTimeout {
    /** Запирать сразу при уходе в фон. */
    const val IMMEDIATELY = 0

    const val AFTER_1_MIN = 60
    const val AFTER_5_MIN = 300

    val OPTIONS = listOf(IMMEDIATELY, AFTER_1_MIN, AFTER_5_MIN)

    fun normalize(seconds: Int): Int = if (seconds in OPTIONS) seconds else IMMEDIATELY
}
