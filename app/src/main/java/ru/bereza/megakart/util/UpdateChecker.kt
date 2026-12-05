package ru.bereza.megakart.util

import java.net.HttpURLConnection
import java.net.URL

/**
 * Проверка новой версии по странице приложения в RuStore.
 *
 * RuStore-обновление внутри приложения работает только для установок
 * из RuStore. Тем, кто ставит APK с форума, остаётся узнать о новой версии
 * и скачать её вручную — для них сравниваем номер версии со страницей.
 */
object UpdateChecker {

    data class Result(val latest: String, val current: String) {
        val hasUpdate: Boolean = compare(latest, current) > 0
    }

    private const val PAGE = "https://www.rustore.ru/catalog/app/ru.bereza.skidka"

    /** Возвращает последнюю версию со страницы RuStore или null, если не вышло. */
    fun latestVersion(): String? = runCatching {
        val connection = (URL(PAGE).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val html = connection.inputStream.bufferedReader().use { it.readText() }
            Regex("\"softwareVersion\":\"([0-9]+(?:\\.[0-9]+)*)\"")
                .find(html)
                ?.groupValues
                ?.getOrNull(1)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** Сравнивает версии по числам: 1.10.0 новее 1.9.0. */
    fun compare(left: String, right: String): Int {
        val a = left.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val b = right.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
