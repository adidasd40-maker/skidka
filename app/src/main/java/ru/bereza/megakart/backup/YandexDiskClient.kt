package ru.bereza.megakart.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Клиент REST API Яндекс.Диска (https://yandex.ru/dev/disk/rest/).
 * Работает только с папкой приложения: полный доступ ко всему диску не запрашивается.
 */
class YandexDiskClient(private val tokenStore: TokenStore) {

    data class DiskInfo(
        val totalSpace: Long,
        val usedSpace: Long,
        val appFolderMode: Boolean,
        val login: String?
    )

    data class Resource(
        val name: String,
        val path: String,
        val size: Long,
        val modified: String?,
        val isDir: Boolean
    )

    class ApiException(
        val statusCode: Int,
        val error: String,
        val description: String?
    ) : IOException(buildString {
        append("Яндекс.Диск: ")
        append(error)
        if (!description.isNullOrBlank()) append(" — ").append(description)
        append(" (код ").append(statusCode).append(")")
    })

    private fun token(): String = tokenStore.token()
        ?: throw ApiException(401, "unauthorized", "Яндекс.Диск не подключён")

    private suspend fun call(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        contentType: String? = null
    ): JSONObject? = withContext(Dispatchers.IO) {
        val params = query.entries.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }
        val url = URL(BASE + path + if (params.isEmpty()) "" else "?$params")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 30_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "OAuth ${token()}")
            setRequestProperty("Accept", "application/json")
            if (contentType != null) setRequestProperty("Content-Type", contentType)
            if (body != null) {
                doOutput = true
                setFixedLengthStreamingMode(body.size)
            }
            instanceFollowRedirects = true
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val json = runCatching { JSONObject(text) }.getOrNull()
                android.util.Log.e(
                    "Backup",
                    "disk $method $path -> $code ${json?.optString("error")} " +
                        "${json?.optString("description") ?: json?.optString("message")}"
                )
                throw ApiException(
                    code,
                    json?.optString("error").orEmpty().ifBlank { "http_$code" },
                    json?.optString("description")?.takeIf { it.isNotBlank() }
                        ?: json?.optString("message")?.takeIf { it.isNotBlank() }
                )
            }
            if (text.isBlank()) null else runCatching { JSONObject(text) }.getOrNull()
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun downloadToBytes(href: String): ByteArray = withContext(Dispatchers.IO) {
        val url = URL(href)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30_000
            readTimeout = 120_000
            instanceFollowRedirects = true
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw ApiException(connection.responseCode, "download_failed", null)
            }
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                input.copyTo(out, 64 * 1024)
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun uploadFromBytes(href: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val url = URL(href)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = 30_000
            readTimeout = 180_000
            doOutput = true
            setFixedLengthStreamingMode(bytes.size)
            setRequestProperty("Content-Type", "application/octet-stream")
            instanceFollowRedirects = true
        }
        try {
            connection.outputStream.use { it.write(bytes) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val text = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw ApiException(code, "upload_failed", text.take(200))
            }
        } finally {
            connection.disconnect()
        }
    }

    /** Определяет, выдан ли токен на отдельную папку приложения (app:/), или на весь диск. */
    suspend fun detectMode(): Boolean {
        return try {
            call("GET", "/resources", mapOf("path" to "app:/"))
            true
        } catch (e: ApiException) {
            if (e.statusCode == 404 || e.statusCode == 403) false else throw e
        }
    }

    suspend fun checkConnection(): DiskInfo {
        val root = call("GET", "/", mapOf("fields" to "total_space,used_space")) ?: JSONObject()
        val appMode = detectMode()
        val login = runCatching { YandexOAuth.fetchLogin(token()) }.getOrNull()
        return DiskInfo(
            totalSpace = root.optLong("total_space"),
            usedSpace = root.optLong("used_space"),
            appFolderMode = appMode,
            login = login
        )
    }

    suspend fun folderPath(): String {
        val appMode = detectMode()
        return if (appMode) "app:/$FOLDER" else "disk:/$FOLDER"
    }

    suspend fun ensureFolder(): String {
        val path = folderPath()
        try {
            call("GET", "/resources", mapOf("path" to path, "limit" to "1"))
        } catch (e: ApiException) {
            if (e.statusCode == 404) {
                call("PUT", "/resources", mapOf("path" to path))
            } else throw e
        }
        return path
    }

    suspend fun list(folderPath: String): List<Resource> {
        // Аудит A-10: постраничный обход (было: только первые 200 файлов).
        val result = ArrayList<Resource>()
        var offset = 0
        val limit = 200
        while (true) {
            val json = try {
                call(
                    "GET",
                    "/resources",
                    mapOf(
                        "path" to folderPath,
                        "limit" to limit.toString(),
                        "offset" to offset.toString(),
                        "sort" to "-created",
                        "fields" to "_embedded.items.name,_embedded.items.path,_embedded.items.size,_embedded.items.modified,_embedded.items.type"
                    )
                )
            } catch (e: ApiException) {
                if (e.statusCode == 404) return emptyList() else throw e
            } ?: return result
            val embedded = json.optJSONObject("_embedded") ?: return result
            val items: JSONArray = embedded.optJSONArray("items") ?: return result
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                result.add(
                    Resource(
                        name = o.optString("name"),
                        path = o.optString("path"),
                        size = o.optLong("size"),
                        modified = o.optString("modified").takeIf { it.isNotBlank() },
                        isDir = o.optString("type") == "dir"
                    )
                )
            }
            if (items.length() < limit) break
            offset += items.length()
        }
        return result
    }

    suspend fun upload(remotePath: String, bytes: ByteArray) {
        // Яндекс требует GET для получения ссылки на загрузку (PUT даёт 403).
        val href = call(
            "GET",
            "/resources/upload",
            mapOf("path" to remotePath, "overwrite" to "true")
        )?.optString("href")
        if (href.isNullOrBlank()) throw ApiException(500, "no_upload_href", null)
        uploadFromBytes(href, bytes)
    }

    suspend fun download(remotePath: String): ByteArray {
        val href = call("GET", "/resources/download", mapOf("path" to remotePath))
            ?.optString("href")
        if (href.isNullOrBlank()) throw ApiException(404, "not_found", remotePath)
        return downloadToBytes(href)
    }

    suspend fun delete(remotePath: String) {
        try {
            call("DELETE", "/resources", mapOf("path" to remotePath, "permanently" to "true"))
        } catch (e: ApiException) {
            if (e.statusCode != 404) throw e
        }
    }

    companion object {
        private const val BASE = "https://cloud-api.yandex.net/v1/disk"
        const val FOLDER = "SkidKa"
    }
}
