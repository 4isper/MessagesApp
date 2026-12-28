package com.m4isper.messagesapp.domain.model

/**
 * Подпись исходящих SMS и MMS: добавляется новой строкой к тексту, который
 * набрал пользователь. Автоответы и повторные отправки идут мимо неё.
 */
object MessageSignature {
    const val MAX_LENGTH = 100

    fun normalize(text: String): String = text.trim().take(MAX_LENGTH)

    /**
     * Текст с подписью. Пустое тело (MMS с одним вложением) становится подписью,
     * а уже стоящая в конце подпись второй раз не дописывается.
     */
    fun apply(
        body: String,
        signature: String,
    ): String {
        val sign = normalize(signature)
        if (sign.isEmpty()) return body
        val text = body.trimEnd()
        return when {
            text.isEmpty() -> sign
            text == sign || text.endsWith("\n$sign") -> text
            else -> "$text\n$sign"
        }
    }
}
