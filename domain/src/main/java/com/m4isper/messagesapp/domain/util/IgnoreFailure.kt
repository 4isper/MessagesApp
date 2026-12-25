package com.m4isper.messagesapp.domain.util

/**
 * Выполняет побочное действие [block], намеренно игнорируя его исключение:
 * сбой необязательной операции (очистка, перенос локальных данных, запись кэша)
 * не должен прерывать основной сценарий.
 */
inline fun ignoreFailure(block: () -> Unit) {
    try {
        block()
    } catch (_: Exception) {
        // Намеренно: см. KDoc.
    }
}
