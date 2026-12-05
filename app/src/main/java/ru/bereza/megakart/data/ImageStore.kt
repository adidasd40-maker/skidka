package ru.bereza.megakart.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Хранение пользовательских изображений карт. Файлы лежат во внутреннем каталоге
 * приложения и не покидают устройство; в облако они попадают только внутри
 * зашифрованной резервной копии.
 */
class ImageStore(private val context: Context) {

    private val dir: File
        get() = File(context.filesDir, "cards").apply { if (!exists()) mkdirs() }

    suspend fun saveCardImage(uri: Uri, cardId: String, side: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeScaled(uri) ?: return@runCatching null
                val oriented = applyExifRotation(uri, bitmap)
                val name = "${cardId}_${side.lowercase()}.jpg"
                val target = File(dir, name)
                FileOutputStream(target).use { out ->
                    oriented.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (oriented !== bitmap) oriented.recycle()
                bitmap.recycle()
                "cards/$name"
            }.getOrNull()
        }

    suspend fun saveRawImage(bytes: ByteArray, cardId: String, side: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = "${cardId}_${side.lowercase()}_${System.currentTimeMillis().toString(36)}.jpg"
                val target = File(dir, name)
                FileOutputStream(target).use { it.write(bytes) }
                "cards/$name"
            }.getOrNull()
        }

    /** Сохраняет готовый PNG (пользовательский макет) во внутренний каталог. */
    suspend fun savePng(bytes: ByteArray, cardId: String, suffix: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = "${cardId}_${suffix}.png"
                val target = File(dir, name)
                FileOutputStream(target).use { it.write(bytes) }
                "cards/$name"
            }.getOrNull()
        }

    fun file(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        val f = File(context.filesDir, relativePath)
        return if (f.exists()) f else null
    }

    fun loadBitmap(relativePath: String?, maxSide: Int = 1600): Bitmap? {
        val f = file(relativePath) ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
                sample *= 2
            }
            BitmapFactory.decodeFile(
                f.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }.getOrNull()
    }

    fun delete(relativePath: String?) {
        file(relativePath)?.delete()
    }

    fun readBytes(relativePath: String?): ByteArray? {
        val f = file(relativePath) ?: return null
        return runCatching { f.readBytes() }.getOrNull()
    }

    fun totalSizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    private fun decodeScaled(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun applyExifRotation(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        return rotated
    }
}
