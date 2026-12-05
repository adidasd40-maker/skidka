package ru.bereza.megakart.backup

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * OAuth Яндекса. Пароль Яндекс ID вводится только на стороне Яндекса;
 * приложение получает код подтверждения или токен и не сохраняет пароль.
 */
object YandexOAuth {

    private const val AUTHORIZE_URL = "https://oauth.yandex.ru/authorize"
    private const val TOKEN_URL = "https://oauth.yandex.ru/token"
    private const val LOGIN_URL = "https://login.yandex.ru/info"

    data class TokenResult(val token: String, val expiresInSeconds: Long)

    fun isConfigured(clientId: String): Boolean = clientId.isNotBlank()

    fun authorizeUrl(clientId: String, redirectUri: String): String =
        "$AUTHORIZE_URL?response_type=code" +
            "&client_id=" + URLEncoder.encode(clientId, "UTF-8") +
            "&redirect_uri=" + URLEncoder.encode(redirectUri, "UTF-8") +
            "&force_confirm=yes"

    /** Извлекает код подтверждения из адреса возврата или токен из фрагмента (implicit-поток). */
    fun extractCode(url: String): String? {
        val uri = Uri.parse(url)
        uri.getQueryParameter("code")?.let { if (it.isNotBlank()) return it }
        val fragment = uri.fragment ?: return null
        fragment.split("&").forEach { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2 && parts[0] == "code" && parts[1].isNotBlank()) return parts[1]
        }
        return null
    }

    fun extractToken(url: String): String? {
        val uri = Uri.parse(url)
        uri.getQueryParameter("access_token")?.let { if (it.isNotBlank()) return it }
        val fragment = uri.fragment ?: return null
        fragment.split("&").forEach { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2 && parts[0] == "access_token" && parts[1].isNotBlank()) return parts[1]
        }
        return null
    }

    suspend fun exchangeCode(
        code: String,
        clientId: String,
        redirectUri: String? = null,
        clientSecret: String? = null
    ): TokenResult = withContext(Dispatchers.IO) {
        val body = buildString {
            append("grant_type=authorization_code")
            append("&code=").append(URLEncoder.encode(code, "UTF-8"))
            append("&client_id=").append(URLEncoder.encode(clientId, "UTF-8"))
            if (!redirectUri.isNullOrBlank()) {
                append("&redirect_uri=").append(URLEncoder.encode(redirectUri, "UTF-8"))
            }
            if (!clientSecret.isNullOrBlank()) {
                append("&client_secret=").append(URLEncoder.encode(clientSecret, "UTF-8"))
            }
        }.toByteArray()
        val connection = (URL(TOKEN_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }
        try {
            connection.outputStream.use { it.write(body) }
            val text = (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (connection.responseCode !in 200..299) {
                throw IOException("Не удалось получить токен Яндекса (код ${connection.responseCode}): $text")
            }
            val json = JSONObject(text)
            val token = json.optString("access_token")
            if (token.isBlank()) throw IOException("Яндекс не вернул токен доступа")
            TokenResult(token, json.optLong("expires_in"))
        } finally {
            connection.disconnect()
        }
    }

    suspend fun fetchLogin(token: String): String? = withContext(Dispatchers.IO) {
        val url = URL("$LOGIN_URL?format=json&oauth_token=" + URLEncoder.encode(token, "UTF-8"))
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
        }
        try {
            if (connection.responseCode !in 200..299) return@withContext null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            json.optString("login").takeIf { it.isNotBlank() }
                ?: json.optString("default_email").takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            null
        } finally {
            connection.disconnect()
        }
    }
}
