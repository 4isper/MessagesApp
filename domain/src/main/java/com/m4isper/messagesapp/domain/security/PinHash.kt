package com.m4isper.messagesapp.domain.security

import java.security.MessageDigest

private const val PIN_SALT = "com.m4isper.messagesapp.pin:"
private const val HEX_RADIX = 16
private const val BYTE_MASK = 0xFF

/** Локальный хэш PIN (SHA-256 с фиксированной солью): сам PIN в настройках не хранится. */
fun hashPin(pin: String): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest((PIN_SALT + pin).toByteArray(Charsets.UTF_8))
        .joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and BYTE_MASK) }

/** PIN приложения: ровно 4 цифры. */
fun isValidPin(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all(Char::isDigit)

const val PIN_LENGTH = 4
