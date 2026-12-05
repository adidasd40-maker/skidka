package ru.bereza.megakart.ui.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.bereza.megakart.barcode.BarcodeFormats

/** Один распознанный код: исходное значение и формат. */
data class DetectedCode(
    val value: String,
    val formatId: String,
    val rawFormat: Int
)

object CodeScanner {

    private val options = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
        .build()

    fun createScanner() = BarcodeScanning.getClient(options)

    /** Распознавание кода на выбранной пользователем фотографии. */
    suspend fun scanImage(context: Context, uri: Uri): List<DetectedCode> =
        withContext(Dispatchers.IO) {
            val bitmap = decode(context, uri) ?: return@withContext emptyList()
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val scanner = createScanner()
                try {
                    val barcodes = Tasks.await(scanner.process(image))
                    barcodes.mapNotNull { it.toDetected() }.distinctBy { it.formatId + "|" + it.value }
                } finally {
                    scanner.close()
                }
            } catch (t: Throwable) {
                emptyList()
            } finally {
                bitmap.recycle()
            }
        }

    private fun decode(context: Context, uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }.getOrNull()
}

/** Преобразование результата ML Kit в модель приложения. */
fun Barcode.toDetected(): DetectedCode? {
    val value = rawValue ?: displayValue ?: return null
    if (value.isBlank()) return null
    val formatId = BarcodeFormats.fromMlKit(format) ?: "CODE_128"
    return DetectedCode(value, formatId, format)
}
