package ru.bereza.megakart.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Тесты формата и криптографии резервных копий (аудит A-16). */
class BackupCryptoTest {

    @Test
    fun `шифрование и расшифровка повторяют данные`() {
        val key = BackupCrypto.generateKey()
        val data = "карты и заметки".toByteArray()
        val encrypted = BackupCrypto.encrypt(data, key)
        assertArrayEquals(data, BackupCrypto.decrypt(encrypted, key))
    }

    @Test
    fun `неверный ключ не расшифровывает архив`() {
        val data = "секрет".toByteArray()
        val encrypted = BackupCrypto.encrypt(data, BackupCrypto.generateKey())
        val wrong = BackupCrypto.generateKey()
        assertNull(runCatching { BackupCrypto.decrypt(encrypted, wrong) }.getOrNull())
    }

    @Test
    fun `код восстановления переживает круговой путь`() {
        val key = BackupCrypto.generateKey()
        val code = BackupCrypto.encodeRecoveryCode(key)
        val decoded = BackupCrypto.decodeRecoveryCode(code)
        assertNotNull(decoded)
        assertArrayEquals(key, decoded)
    }

    @Test
    fun `повреждённый код возвращает null`() {
        assertNull(BackupCrypto.decodeRecoveryCode("НЕ-КОД"))
        assertNull(BackupCrypto.decodeRecoveryCode(""))
    }

    @Test
    fun `повреждённый архив не расшифровывается`() {
        val key = BackupCrypto.generateKey()
        val encrypted = BackupCrypto.encrypt("данные".toByteArray(), key)
        encrypted[encrypted.size - 1] = (encrypted.last().toInt() xor 0xFF).toByte()
        assertNull(runCatching { BackupCrypto.decrypt(encrypted, key) }.getOrNull())
    }

    @Test
    fun `пустые данные шифруются и расшифровываются`() {
        val key = BackupCrypto.generateKey()
        val encrypted = BackupCrypto.encrypt(ByteArray(0), key)
        assertTrue(encrypted.isNotEmpty())
        assertArrayEquals(ByteArray(0), BackupCrypto.decrypt(encrypted, key))
    }
}
