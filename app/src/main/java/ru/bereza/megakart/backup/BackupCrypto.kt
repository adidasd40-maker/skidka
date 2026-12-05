package ru.bereza.megakart.backup

import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Шифрование резервной копии: AES-256-GCM на устройстве до передачи в облако.
 * Ключ выводится из кода восстановления (256 бит) через HKDF-SHA-256 с
 * уникальной солью для каждой копии. Код восстановления хранится отдельно от
 * архива и никогда не попадает в облако.
 */
object BackupCrypto {

    private const val MAGIC = "MKBAK1"
    private const val FORMAT_VERSION: Byte = 1
    private const val KEY_SIZE = 32
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val KEY_ID_SIZE = 8
    private const val TAG_BITS = 128
    private const val HEADER_SIZE = 6 + 1 + KEY_ID_SIZE + SALT_SIZE + IV_SIZE

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun generateKey(): ByteArray = ByteArray(KEY_SIZE).also { SecureRandom().nextBytes(it) }

    /** Код восстановления: 52 символа base32, сгруппированные по четыре. */
    fun encodeRecoveryCode(key: ByteArray): String {
        val encoded = base32Encode(key)
        return encoded.chunked(4).joinToString("-")
    }

    fun decodeRecoveryCode(code: String): ByteArray? {
        val cleaned = code.uppercase().filter { it.isLetterOrDigit() }
        if (cleaned.isEmpty()) return null
        return runCatching { base32Decode(cleaned) }.getOrNull()?.takeIf { it.size == KEY_SIZE }
    }

    fun keyId(key: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(key).copyOf(KEY_ID_SIZE)

    fun keyIdHex(keyId: ByteArray): String = keyId.joinToString("") { "%02x".format(it) }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun encrypt(payload: ByteArray, key: ByteArray): ByteArray {
        val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { SecureRandom().nextBytes(it) }
        val derived = hkdf(key, salt, "megakart-backup-v1".toByteArray(), KEY_SIZE)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(derived, "AES"),
            GCMParameterSpec(TAG_BITS, iv)
        )
        val encrypted = cipher.doFinal(payload)
        val out = ByteArrayOutputStream(HEADER_SIZE + encrypted.size)
        out.write(MAGIC.toByteArray(Charsets.US_ASCII))
        out.write(FORMAT_VERSION.toInt())
        out.write(keyId(key))
        out.write(salt)
        out.write(iv)
        out.write(encrypted)
        return out.toByteArray()
    }

    fun keyIdOf(file: ByteArray): String? {
        if (file.size < HEADER_SIZE) return null
        if (!String(file, 0, 6, Charsets.US_ASCII).equals(MAGIC)) return null
        return keyIdHex(file.copyOfRange(7, 7 + KEY_ID_SIZE))
    }

    fun versionOf(file: ByteArray): Int {
        if (file.size < 7) return -1
        return file[6].toInt()
    }

    class WrongKeyException(message: String) : Exception(message)

    fun decrypt(file: ByteArray, key: ByteArray): ByteArray {
        if (file.size <= HEADER_SIZE) throw IllegalArgumentException("Файл копии повреждён")
        if (!String(file, 0, 6, Charsets.US_ASCII).equals(MAGIC)) {
            throw IllegalArgumentException("Это не файл резервной копии МегаКарт")
        }
        var offset = 6
        val version = file[offset].toInt()
        offset += 1
        if (version > FORMAT_VERSION.toInt()) {
            throw IllegalArgumentException("Версия копии $version новее, чем поддерживает приложение")
        }
        val storedKeyId = file.copyOfRange(offset, offset + KEY_ID_SIZE)
        offset += KEY_ID_SIZE
        if (!storedKeyId.contentEquals(keyId(key))) {
            throw WrongKeyException("Код восстановления не подходит к этой копии")
        }
        val salt = file.copyOfRange(offset, offset + SALT_SIZE)
        offset += SALT_SIZE
        val iv = file.copyOfRange(offset, offset + IV_SIZE)
        offset += IV_SIZE
        val ciphertext = file.copyOfRange(offset, file.size)
        val derived = hkdf(key, salt, "megakart-backup-v1".toByteArray(), KEY_SIZE)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(derived, "AES"),
            GCMParameterSpec(TAG_BITS, iv)
        )
        return try {
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw WrongKeyException("Не удалось расшифровать копию: неверный код или повреждённый файл")
        }
    }

    private fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val out = ByteArrayOutputStream()
        var block = ByteArray(0)
        var counter = 1
        while (out.size() < length) {
            mac.reset()
            mac.update(block)
            mac.update(info)
            mac.update(counter.toByte())
            block = mac.doFinal()
            out.write(block)
            counter++
            if (counter > 255) break
        }
        return out.toByteArray().copyOf(length)
    }

    private fun base32Encode(data: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                val index = (buffer shr (bits - 5)) and 0x1F
                sb.append(ALPHABET[index])
                bits -= 5
            }
        }
        if (bits > 0) {
            val index = (buffer shl (5 - bits)) and 0x1F
            sb.append(ALPHABET[index])
        }
        return sb.toString()
    }

    private fun base32Decode(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (char in text) {
            val index = ALPHABET.indexOf(char)
            if (index < 0) throw IllegalArgumentException("Недопустимый символ в коде")
            buffer = (buffer shl 5) or index
            bits += 5
            if (bits >= 8) {
                out.write((buffer shr (bits - 8)) and 0xFF)
                bits -= 8
            }
        }
        return out.toByteArray()
    }
}
