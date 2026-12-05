package ru.bereza.megakart.backup

import ru.bereza.megakart.data.SecureStore

/**
 * Токен Яндекс.Диска хранится только в защищённом хранилище и никогда не
 * попадает в резервные копии, журналы или открытые настройки.
 */
class TokenStore(private val secureStore: SecureStore) {

    fun token(): String? = secureStore.get(KEY_TOKEN)?.takeIf { it.isNotBlank() }

    fun isConnected(): Boolean = token() != null

    /**
     * Сохраняет токен. Аудит A-07: результат записи проверяется —
     * раньше сбой Keystore оставался незамеченным, и экран показывал
     * «подключено», хотя токен не сохранился.
     * @return true, если токен реально записан и прочитан обратно.
     */
    fun save(token: String, login: String?, expiresAt: Long?): Boolean {
        val tokenOk = secureStore.put(KEY_TOKEN, token) &&
            secureStore.get(KEY_TOKEN) == token
        if (!tokenOk) return false
        secureStore.put(KEY_LOGIN, login.orEmpty())
        secureStore.put(KEY_EXPIRES, (expiresAt ?: 0L).toString())
        return true
    }

    fun login(): String? = secureStore.get(KEY_LOGIN)?.takeIf { it.isNotBlank() }

    fun expiresAt(): Long = secureStore.get(KEY_EXPIRES)?.toLongOrNull() ?: 0L

    fun clear() {
        secureStore.remove(KEY_TOKEN)
        secureStore.remove(KEY_LOGIN)
        secureStore.remove(KEY_EXPIRES)
    }

    companion object {
        private const val KEY_TOKEN = "yandex_token"
        private const val KEY_LOGIN = "yandex_login"
        private const val KEY_EXPIRES = "yandex_expires_at"
    }
}
