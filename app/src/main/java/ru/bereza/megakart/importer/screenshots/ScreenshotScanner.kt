package ru.bereza.megakart.importer.screenshots

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.data.db.StoreEntity
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs

/** Одна карта, распознанная на скриншоте. */
data class ScannedCard(
    val id: String,
    val storeName: String,
    val storeId: String?,
    val categoryId: String,
    val code: String,
    val format: String,
    val coverPath: String?,
    val confidence: Float,
    val fileName: String
)

/**
 * Разбор скриншотов: штрихкод ищем сканером ML Kit, текст — Tesseract (русский),
 * обложку карты вырезаем по границам цветного блока.
 *
 * Всё на устройстве: изображения не покидают телефон.
 */
class ScreenshotScanner(private val context: Context) {

    private val barcodeClient = BarcodeScanning.getClient()
    private var tesseract: TessBaseAPI? = null
    private var tesseractReady = false

    suspend fun scan(uri: Uri, fileName: String, stores: List<StoreEntity>): ScannedCard? =
        withContext(Dispatchers.Default) {
            val bitmap = decode(uri) ?: return@withContext null
            try {
                val barcode = detectBarcode(bitmap)
                val text = recognizeText(bitmap)
                val store = matchStore(text, barcode?.rawValue, stores)
                val code = extractCode(barcode, text)
                val format = barcode?.let { BarcodeFormats.fromMlKit(it.format) }
                    ?: guessFormat(code)
                val cover = cropCover(bitmap, barcode?.boundingBox?.top)
                val coverPath = cover?.let { saveCover(it, fileName) }

                val name = store?.name
                    ?: pickHeaderLine(text)
                    ?: "Магазин"

                android.util.Log.d(
                    "ShotScan",
                    "file=$fileName barcode=${barcode?.rawValue} textLen=${text.length} " +
                        "store=${store?.name} name=$name code=$code"
                )

                val confidence = when {
                    store != null && code.isNotBlank() -> 0.95f
                    code.isNotBlank() -> 0.75f
                    store != null -> 0.5f
                    else -> 0.3f
                }
                ScannedCard(
                    id = java.util.UUID.randomUUID().toString(),
                    storeName = name,
                    storeId = store?.id,
                    categoryId = store?.categoryId ?: guessCategory(name),
                    code = code,
                    format = format,
                    coverPath = coverPath,
                    confidence = confidence,
                    fileName = fileName
                )
            } finally {
                bitmap.recycle()
            }
        }

    private fun decode(uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }.getOrNull()

    private suspend fun detectBarcode(bitmap: Bitmap): Barcode? =
        suspendCancellableCoroutine { continuation ->
            val image = InputImage.fromBitmap(bitmap, 0)
            barcodeClient.process(image)
                .addOnSuccessListener { codes ->
                    continuation.resume(codes.maxByOrNull { it.rawValue?.length ?: 0 })
                }
                .addOnFailureListener { continuation.resume(null) }
        }

    private fun recognizeText(bitmap: Bitmap): String {
        val api = ensureTesseract() ?: return ""
        return runCatching {
            api.setImage(bitmap)
            api.utF8Text ?: ""
        }.getOrDefault("")
    }

    private fun ensureTesseract(): TessBaseAPI? {
        tesseract?.let { if (tesseractReady) return it }
        return runCatching {
            val dataDir = File(context.filesDir, "tessdata").apply { mkdirs() }
            copyTrainedData(dataDir)
            android.util.Log.d(
                "ShotScan",
                "tessdata: " + dataDir.list()?.joinToString() + " size=" + dataDir.listFiles()?.sumOf { it.length() }
            )
            val api = TessBaseAPI()
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            // Tesseract ждёт путь к родительской папке, внутри которой лежит tessdata.
            val initialized = api.init(context.filesDir.absolutePath, "rus+eng")
            android.util.Log.d("ShotScan", "tesseract init=$initialized")
            if (!initialized) {
                api.recycle()
                return null
            }
            tesseract = api
            tesseractReady = true
            api
        }.onFailure { android.util.Log.e("ShotScan", "tesseract error: ${it.message}", it) }
            .getOrNull()
    }

    private fun copyTrainedData(target: File) {
        val assets = context.assets
        val files = assets.list("tessdata").orEmpty()
        files.forEach { name ->
            val out = File(target, name)
            if (out.exists() && out.length() > 0) return@forEach
            runCatching {
                assets.open("tessdata/$name").use { input ->
                    FileOutputStream(out).use { output -> input.copyTo(output) }
                }
            }
        }
    }

    /** Ищем магазин в каталоге по тексту скриншота: чем длиннее совпадение, тем точнее. */
    private fun matchStore(text: String, rawValue: String?, stores: List<StoreEntity>): StoreEntity? {
        if (text.isBlank()) return null
        val haystack = text.lowercase().replace('ё', 'е')
        var best: StoreEntity? = null
        var bestLength = 0
        stores.forEach { store ->
            val needle = store.name.lowercase().replace('ё', 'е').trim()
            if (needle.length < 4) return@forEach
            if (haystack.contains(needle) && needle.length > bestLength) {
                best = store
                bestLength = needle.length
            }
        }
        return best
    }

    /** Номер: сначала штрихкод, затем самое длинное правдоподобное число из текста. */
    private fun extractCode(barcode: Barcode?, text: String): String {
        val raw = barcode?.rawValue?.trim().orEmpty()
        if (raw.isNotEmpty()) return formatRawValue(raw)
        val candidates = Regex("""[A-Za-zА-Яа-я0-9][A-Za-zА-Яа-я0-9 \-]{6,30}""")
            .findAll(text)
            .map { it.value.trim() }
            .filter { value ->
                val digits = value.count { it.isDigit() }
                digits >= 6 && value.length <= 30
            }
            .sortedByDescending { it.count { ch -> ch.isDigit() } }
            .toList()
        val best = candidates.firstOrNull() ?: return ""
        return formatRawValue(best)
    }

    /**
     * В штрихкодах встречаются буквенные префиксы («E7008000680781900»).
     * Если букв немного — оставляем значение как есть, иначе берём цифры.
     */
    private fun formatRawValue(raw: String): String {
        val compact = raw.trim()
        val digits = compact.filter { it.isDigit() }
        val letters = compact.count { it.isLetter() }
        return when {
            letters == 0 -> digits.ifEmpty { compact }
            compact.length <= 40 && letters <= 8 -> compact.uppercase()
            digits.length >= 6 -> digits
            else -> compact
        }
    }

    private fun guessFormat(code: String): String = when {
        code.length == 13 && code.all { it.isDigit() } -> "EAN_13"
        code.length == 12 && code.all { it.isDigit() } -> "UPC_A"
        code.length == 8 && code.all { it.isDigit() } -> "EAN_8"
        code.length > 20 -> "CODE_128"
        else -> "CODE_128"
    }

    /** Первая «человеческая» строка сверху — обычно название магазина в шапке. */
    private fun pickHeaderLine(text: String): String? {
        val ownUi = listOf(
            "скидка", "скриншот", "импорт", "снять", "выбрать", "настройки",
            "резерв", "категории", "все ваши карты", "добавить карту", "поиск"
        )
        return text.lines()
            .map { it.trim() }
            .filter { line -> line.length in 3..32 }
            .filter { line -> line.any { it.isLetter() } }
            .filter { line -> !Regex("""^\d{1,2}[:.]\d{2}$""").matches(line) }
            .filter { line -> !line.contains("%") }
            .filter { line -> line.count { it.isDigit() } <= 3 }
            .filter { line -> ownUi.none { word -> line.lowercase().contains(word) } }
            .firstOrNull()
    }

    private fun guessCategory(name: String): String {
        val lower = name.lowercase()
        return when {
            listOf("аптек", "здоров", "мед").any { lower.contains(it) } -> "pharmacy"
            listOf("магнит", "пятёроч", "пятероч", "лента", "перекрёст", "перекрест", "вкус", "продукт").any { lower.contains(it) } -> "products"
            listOf("азс", "заправ", "нефт", "газ").any { lower.contains(it) } -> "fuel"
            listOf("спорт", "фитнес").any { lower.contains(it) } -> "sport"
            listOf("мвидео", "м.видео", "dns", "эльдорадо", "технопарк").any { lower.contains(it) } -> "electronics"
            listOf("кафе", "рестор", "кофе", "пицц", "бургер").any { lower.contains(it) } -> "cafe"
            listOf("красот", "салон", "парикмах").any { lower.contains(it) } -> "beauty"
            else -> "other"
        }
    }

    /**
     * Обложка карты — крупный блок в верхней части скриншота. Если известен
     * штрихкод, берём всё, что выше него; иначе — первые ~40 % высоты.
     */
    private fun cropCover(bitmap: Bitmap, barcodeTop: Int?): Bitmap? {
        val width = bitmap.width
        val height = bitmap.height
        if (width < 100 || height < 300) return null

        val top = (height * 0.06f).toInt()
        val bottom = when {
            barcodeTop != null && barcodeTop > height * 0.2f -> barcodeTop - (height * 0.01f).toInt()
            else -> (height * 0.42f).toInt()
        }
        if (bottom - top < height * 0.12f) return null

        val background = bitmap.getPixel(3, height - 4)
        fun columnFilled(x: Int): Boolean {
            var different = 0
            var total = 0
            var y = top
            while (y < bottom) {
                total++
                if (isDifferent(bitmap.getPixel(x, y), background)) different++
                y += 6
            }
            return total > 0 && different.toFloat() / total > 0.45f
        }

        var left = 0
        var right = width - 1
        while (left < width / 4 && !columnFilled(left)) left += 4
        while (right > width * 3 / 4 && !columnFilled(right)) right -= 4
        if (right - left < width * 0.4) return null

        return runCatching {
            Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        }.getOrNull()
    }

    private fun isDifferent(a: Int, b: Int): Boolean {
        val dr = abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF))
        val dg = abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF))
        val db = abs((a and 0xFF) - (b and 0xFF))
        return dr + dg + db > 60
    }

    private fun saveCover(cover: Bitmap, fileName: String): String? = runCatching {
        val dir = File(context.cacheDir, "screenshot_covers").apply { mkdirs() }
        val file = File(dir, "cover_" + System.currentTimeMillis() + "_" + fileName.hashCode() + ".jpg")
        FileOutputStream(file).use { out ->
            cover.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        cover.recycle()
        file.absolutePath
    }.getOrNull()
}
