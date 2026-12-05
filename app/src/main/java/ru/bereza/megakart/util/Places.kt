package ru.bereza.megakart.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

/**
 * Работа с внешними картами: открыть поиск магазина в Яндекс.Картах, 2ГИС или
 * Google Картах и разобрать координаты, которыми пользователь поделился обратно.
 *
 * Приложение не требует ключей картографических SDK: пользователь выбирает место
 * в привычном приложении, а «СкидКа» принимает ссылку или координаты.
 */
object Places {

    private const val YANDEX_MAPS_WEB = "https://yandex.ru/maps/"
    private const val TWOGIS_WEB = "https://2gis.ru/search/"
    private const val GOOGLE_MAPS_WEB = "https://maps.google.com/"

    fun openYandexMaps(context: Context, query: String): Boolean =
        open(
            context,
            listOf(
                Intent(Intent.ACTION_VIEW, Uri.parse("yandexmaps://maps.yandex.ru/?text=" + Uri.encode(query))),
                Intent(Intent.ACTION_VIEW, Uri.parse(YANDEX_MAPS_WEB + "?text=" + Uri.encode(query)))
            )
        )

    fun open2Gis(context: Context, query: String): Boolean =
        open(
            context,
            listOf(
                Intent(Intent.ACTION_VIEW, Uri.parse("dgis://2gis.ru/search/" + Uri.encode(query))),
                Intent(Intent.ACTION_VIEW, Uri.parse(TWOGIS_WEB + Uri.encode(query)))
            )
        )

    fun openGoogleMaps(context: Context, query: String): Boolean =
        open(
            context,
            listOf(
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query))),
                Intent(Intent.ACTION_VIEW, Uri.parse(GOOGLE_MAPS_WEB + "?q=" + Uri.encode(query)))
            )
        )

    private fun open(context: Context, intents: List<Intent>): Boolean {
        intents.forEach { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { context.startActivity(intent); true }.getOrDefault(false)
            if (resolved) return true
        }
        return false
    }

    /** Координаты из текста: без сети, только разбор строки. */
    fun parseCoordinates(text: String?): GeoPoint? {
        if (text.isNullOrBlank()) return null
        val decoded = runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)

        // Яндекс.Карты: ll=долгота,широта и pt=долгота,широта
        findPair(decoded, """[?&](?:ll|pt)=(-?\d{1,3}(?:[.,]\d+)?)(?:%2C|,)(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (lon, lat) -> valid(lat, lon)?.let { return it } }

        // 2ГИС и Яндекс: m=долгота,широта/зум, center=долгота,широта
        findPair(decoded, """[?&](?:m|center|sll)=(-?\d{1,3}(?:[.,]\d+)?)(?:%2C|,|%2F|/)(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (lon, lat) -> valid(lat, lon)?.let { return it } }

        // Google: !3dширота!4dдолгота в «тяжёлых» ссылках
        findPair(decoded, """!3d(-?\d{1,3}(?:[.,]\d+)?)!4d(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (lat, lon) -> valid(lat, lon)?.let { return it } }

        // Google: @широта,долгота,зум
        findPair(decoded, """@(-?\d{1,3}(?:[.,]\d+)?),(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (lat, lon) -> valid(lat, lon)?.let { return it } }

        // Google: ?q=широта,долгота
        findPair(decoded, """[?&](?:q|query|destination)=(-?\d{1,3}(?:[.,]\d+)?)(?:%2C|,)(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (a, b) -> valid(a, b)?.let { return it } ?: valid(b, a)?.let { return it } }

        // geo:широта,долгота
        findPair(decoded, """geo:(-?\d{1,3}(?:[.,]\d+)?),(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (lat, lon) -> valid(lat, lon)?.let { return it } }

        // 2ГИС: /geo/широта,долгота
        findPair(decoded, """2gis\.[a-z]+/geo/(-?\d{1,3}(?:[.,]\d+)?)(?:%2C|,)(-?\d{1,3}(?:[.,]\d+)?)""")
            ?.let { (a, b) -> valid(a, b)?.let { return it } ?: valid(b, a)?.let { return it } }

        // Любая пара чисел в тексте: считаем «широта, долгота».
        Regex("""(-?\d{1,3}[.,]\d{3,})[\s,;]+(-?\d{1,3}[.,]\d{3,})""")
            .findAll(decoded).forEach { match ->
                val first = toDouble(match.groupValues[1]) ?: return@forEach
                val second = toDouble(match.groupValues[2]) ?: return@forEach
                valid(first, second)?.let { return it }
                // Если первое число не помещается в широту, меняем порядок.
                if (first > 90) valid(second, first)?.let { return it }
            }

        return null
    }

    /**
     * Координаты из ссылки, в том числе короткой.
     *
     * Короткие ссылки («yandex.ru/maps/-/…», «maps.app.goo.gl/…», «2gis.ru/…»)
     * не содержат координат в самой строке — переходим по редиректам и, если
     * страница отдала HTML, ищем координаты в нём.
     */
    suspend fun resolveCoordinates(text: String?): GeoPoint? {
        parseCoordinates(text)?.let { return it }
        val url = Regex("""https?://\S+""").find(text ?: return null)?.value ?: return null
        return withContext(Dispatchers.IO) {
            val expanded = expandUrl(url) ?: return@withContext null
            parseCoordinates(expanded) ?: run {
                val body = httpGet(expanded) ?: return@withContext null
                parseCoordinates(body)
            }
        }
    }

    private fun expandUrl(url: String): String? {
        var current = url
        repeat(5) {
            val connection = runCatching {
                (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 7000
                    readTimeout = 7000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                }
            }.getOrNull() ?: return current

            val code = runCatching { connection.responseCode }.getOrDefault(0)
            val location = connection.getHeaderField("Location")
            runCatching { connection.disconnect() }
            if (code in 300..399 && !location.isNullOrBlank()) {
                current = if (location.startsWith("http")) {
                    location
                } else {
                    runCatching { URL(URL(current), location).toString() }.getOrDefault(current)
                }
            } else {
                return current
            }
        }
        return current
    }

    private fun httpGet(url: String): String? {
        val connection = runCatching {
            (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            }
        }.getOrNull() ?: return null
        return runCatching {
            BufferedReader(connection.inputStream.reader()).use { reader ->
                val buffer = CharArray(4096)
                val builder = StringBuilder()
                var read = reader.read(buffer)
                var total = 0
                while (read > 0 && total < 200_000) {
                    builder.append(buffer, 0, read)
                    total += read
                    read = reader.read(buffer)
                }
                builder.toString()
            }
        }.getOrNull()
    }

    private fun findPair(text: String, pattern: String): Pair<Double, Double>? {
        val match = Regex(pattern, RegexOption.IGNORE_CASE).find(text) ?: return null
        val first = toDouble(match.groupValues[1]) ?: return null
        val second = toDouble(match.groupValues[2]) ?: return null
        return first to second
    }

    private fun toDouble(value: String): Double? = value.replace(',', '.').toDoubleOrNull()

    private fun valid(lat: Double, lon: Double): GeoPoint? =
        if (lat in -90.0..90.0 && lon in -180.0..180.0 && !(lat == 0.0 && lon == 0.0)) {
            GeoPoint(lat, lon)
        } else null
}
