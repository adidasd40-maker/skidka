package ru.bereza.megakart.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * Обновления из GitHub Releases.
 *
 * Проверяет последний релиз публичного репозитория, сравнивает версию
 * с установленной, показывает список изменений из описания релиза
 * и скачивает APK во внутренний каталог приложения.
 *
 * Установку выполняет системный установщик — приложение только отдаёт
 * ему файл через FileProvider. Скачивание идёт во внутренний каталог,
 * поэтому разрешение на запись во внешнее хранилище не нужно.
 */
object GitHubUpdates {

    /** Владелец и репозиторий, из которого берутся релизы. */
    private const val OWNER = "adidasd40-maker"
    private const val REPO = "skidka"

    // Список релизов, а не /latest: /latest не возвращает предрелизы,
    // а бета-версии помечаются именно как prerelease.
    private const val API = "https://api.github.com/repos/$OWNER/$REPO/releases"

    /** Страница релизов для случая, когда автоматическая установка недоступна. */
    const val RELEASES_PAGE = "https://github.com/$OWNER/$REPO/releases"

    /** Сведения о найденном обновлении. */
    data class Release(
        val tag: String,
        val version: String,
        val notes: String,
        val apkUrl: String,
        val apkName: String
    )

    /**
     * Спрашивает GitHub о последнем релизе.
     * Возвращает null, если сети нет, релизов нет или ответ не разобрался.
     */
    fun latest(): Release? = runCatching {
        val connection = (URL(API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "SkidKa-Android")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val list = org.json.JSONArray(body)
            // Первый элемент — самый свежий релиз; черновики пропускаем.
            var json: JSONObject? = null
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                if (item.optBoolean("draft")) continue
                json = item
                break
            }
            if (json == null) return null
            val tag = json.optString("tag_name").trim()
            if (tag.isEmpty()) return null
            // Из тега берём номер версии: v1.6.3 или 1.6.3 → 1.6.3
            val version = tag.removePrefix("v").trim()
            val notes = json.optString("body").trim()
            val assets = json.optJSONArray("assets") ?: return null
            var url = ""
            var name = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name")
                if (!assetName.endsWith(".apk", ignoreCase = true)) continue
                url = asset.optString("browser_download_url")
                name = assetName
                break
            }
            if (url.isEmpty()) return null
            Release(tag = tag, version = version, notes = notes, apkUrl = url, apkName = name)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /**
     * Скачивает APK релиза во внутренний каталог обновлений.
     * @param onProgress 0..100 для индикатора.
     * @return готовый файл или null при ошибке.
     */
    fun download(
        context: Context,
        release: Release,
        onProgress: (Int) -> Unit = {}
    ): File? = runCatching {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Чистим прошлые загрузки: одна установка — один файл.
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, release.apkName.ifBlank { "skidka-${release.version}.apk" })

        val connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "SkidKa-Android")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val total = connection.contentLengthLong
            var read = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count <= 0) break
                        output.write(buffer, 0, count)
                        read += count
                        if (total > 0) {
                            onProgress(((read * 100 / total).toInt()).coerceIn(0, 100))
                        }
                    }
                }
            }
            if (target.length() <= 0L) return null
            target
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /**
     * Открывает системный установщик для скачанного APK.
     * Возвращает false, если установка недоступна (нет разрешения на
     * установку из неизвестных источников).
     */
    fun install(context: Context, apk: File): Boolean {
        if (!canInstall(context)) return false
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Разрешена ли установка APK из этого приложения. */
    fun canInstall(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }.getOrDefault(false)

    /** Экран настроек, где включается установка из неизвестных источников. */
    fun openInstallSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)
        }
        runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Открывает страницу релизов в браузере. */
    fun openReleases(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Сравнивает версии по числам: 1.10.0 новее 1.9.0. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
