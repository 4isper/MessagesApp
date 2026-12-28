package com.m4isper.messagesapp.presentation.security

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.m4isper.messagesapp.domain.security.PIN_LENGTH

/**
 * Ввод PIN на паде: цифры и флаг ошибки. Длина всегда [PIN_LENGTH], поэтому
 * последняя цифра сама запускает проверку — отдельная кнопка не нужна.
 * Ошибка очищает ввод, чтобы следующую попытку начать с чистого листа.
 */
internal class LockPinEntry {
    var pin: String by mutableStateOf("")
        private set
    var failed: Boolean by mutableStateOf(false)
        private set

    /** Добавляет цифру; true — набрана полная длина, пора проверять. */
    fun append(digit: Int): Boolean {
        pin = (pin + digit).take(PIN_LENGTH)
        failed = false
        return pin.length == PIN_LENGTH
    }

    fun delete() {
        pin = pin.dropLast(1)
        failed = false
    }

    /** Неверный PIN: поле очищается, ошибка подсвечивается до следующей цифры. */
    fun fail() {
        failed = true
        pin = ""
    }

    /** Успешная проверка: экран ещё мгновение в композиции — пад должен быть пуст. */
    fun clear() {
        failed = false
        pin = ""
    }
}

/** Шаг установки PIN: сначала код, затем его повтор. */
internal enum class SetupStage {
    FIRST,
    REPEAT,
}

/**
 * Состояние двухшаговой установки PIN: на первом шаге код подтверждается
 * клавишей «Далее», повтор сверяется сам, как только набрана длина первого кода.
 */
internal class SetupPinEntry {
    var stage: SetupStage by mutableStateOf(SetupStage.FIRST)
        private set
    var pin: String by mutableStateOf("")
        private set

    /** Код с первого шага; на нём же хранится итог установки. */
    var first: String by mutableStateOf("")
        private set
    var mismatch: Boolean by mutableStateOf(false)
        private set

    /** Первый шаг подтверждается, только когда набраны все цифры. */
    val confirmEnabled: Boolean
        get() = stage == SetupStage.FIRST && pin.length == PIN_LENGTH

    /** Добавляет цифру; true — повтор набрал длину первого кода, пора сверять. */
    fun append(digit: Int): Boolean {
        pin = (pin + digit).take(PIN_LENGTH)
        mismatch = false
        return stage == SetupStage.REPEAT && pin.length == PIN_LENGTH
    }

    fun delete() {
        pin = pin.dropLast(1)
        mismatch = false
    }

    /** Первый шаг подтверждён: код запомнен, начинается повтор. */
    fun confirmFirst() {
        if (!confirmEnabled) return
        first = pin
        pin = ""
        stage = SetupStage.REPEAT
    }

    /** Сверяет повтор; false — не совпал: ввод очищается, ошибка подсвечивается. */
    fun confirmPair(): Boolean {
        val ok = pin == first
        mismatch = !ok
        if (!ok) pin = ""
        return ok
    }
}
