package com.m4isper.messagesapp.domain.backup

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Парольное шифрование файла экспорта: AES-256-GCM, ключ из пароля через
 * PBKDF2-HMAC-SHA256 со случайной солью. Формат — одна строка
 * `MESSAGESAPP-ENC-V1:<соль>:<iv>:<шифротекст>` в Base64.
 */
private const val ENCRYPTED_PREFIX = "MESSAGESAPP-ENC-V1:"
private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
private const val KEY_BITS = 256
private const val KDF_ITERATIONS = 100_000
private const val SALT_BYTES = 16
private const val IV_BYTES = 12
private const val TAG_BITS = 128
private const val PART_COUNT = 3

fun isEncryptedBackup(text: String): Boolean = text.trimStart().startsWith(ENCRYPTED_PREFIX)

/** Шифрует текст экспорта паролем; каждый вызов даёт новый шифротекст из-за случайных соли и IV. */
fun encryptBackup(
    plainText: String,
    password: String,
    random: SecureRandom = SecureRandom(),
): String {
    val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
    val iv = ByteArray(IV_BYTES).also(random::nextBytes)
    val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
    cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
    val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val encoder = Base64.getEncoder()
    return buildString {
        append(ENCRYPTED_PREFIX)
        append(encoder.encodeToString(salt)).append(':')
        append(encoder.encodeToString(iv)).append(':')
        append(encoder.encodeToString(encrypted))
    }
}

/** Расшифровывает файл; `null` — неверный пароль, повреждённые данные или чужой формат. */
fun decryptBackup(
    encryptedText: String,
    password: String,
): String? {
    val trimmed = encryptedText.trim()
    if (!trimmed.startsWith(ENCRYPTED_PREFIX)) return null
    return runCatching {
        val parts = trimmed.removePrefix(ENCRYPTED_PREFIX).split(':')
        require(parts.size == PART_COUNT)
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(parts[0])
        val iv = decoder.decode(parts[1])
        val data = decoder.decode(parts[2])
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES)
        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    }.getOrNull()
}

private fun deriveKey(
    password: String,
    salt: ByteArray,
): SecretKeySpec {
    val spec = PBEKeySpec(password.toCharArray(), salt, KDF_ITERATIONS, KEY_BITS)
    val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
    return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
}
