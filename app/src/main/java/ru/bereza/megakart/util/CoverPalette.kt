package ru.bereza.megakart.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.toArgb
import ru.bereza.megakart.ui.theme.cardPalettes

/**
 * Подбирает палитру карты по её обложке.
 *
 * Берём уменьшенную копию картинки, считаем средней цвет насыщенных пикселей
 * (белый фон и чёрный текст не учитываем) и находим ближайшую палитру
 * приложения — так карта «в тон» своему макету без ручного выбора.
 */
object CoverPalette {

    /** ARGB среднего цвета обложки или null, если картинку не прочитать. */
    fun dominantColor(context: Context, artworkAsset: String?, frontPath: String?): Int? {
        val bitmap = loadBitmap(context, artworkAsset, frontPath) ?: return null
        val scaled = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        var r = 0L
        var g = 0L
        var b = 0L
        var count = 0
        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val pixel = scaled.getPixel(x, y)
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha < 128) continue
                val red = (pixel shr 16) and 0xFF
                val green = (pixel shr 8) and 0xFF
                val blue = pixel and 0xFF
                val max = maxOf(red, green, blue)
                val min = minOf(red, green, blue)
                // Белый фон и серый текст пропускаем: они не задают цвет карты.
                if (max > 235 && min > 225) continue
                if (max - min < 28) continue
                r += red
                g += green
                b += blue
                count++
            }
        }
        if (count == 0) return null
        return (0xFF shl 24) or
            (((r / count).toInt() and 0xFF) shl 16) or
            (((g / count).toInt() and 0xFF) shl 8) or
            ((b / count).toInt() and 0xFF)
    }

    /** Идентификатор ближайшей палитры приложения. */
    fun nearestPalette(argb: Int): String {
        val red = (argb shr 16) and 0xFF
        val green = (argb shr 8) and 0xFF
        val blue = argb and 0xFF
        return cardPalettes.minByOrNull { palette ->
            val candidate = palette.start.toArgb()
            val cr = ((candidate shr 16) and 0xFF)
            val cg = ((candidate shr 8) and 0xFF)
            val cb = (candidate and 0xFF)
            // Взвешенная разница: глаз чувствительнее к зелёному.
            val dr = (red - cr).toDouble()
            val dg = (green - cg).toDouble()
            val db = (blue - cb).toDouble()
            2 * dr * dr + 4 * dg * dg + 3 * db * db
        }?.id ?: "violet"
    }

    private fun loadBitmap(context: Context, artworkAsset: String?, frontPath: String?): Bitmap? {
        frontPath?.let { path ->
            AppFiles.resolve(context, path)?.let { file ->
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                    ?.let { return it }
            }
        }
        val asset = artworkAsset ?: return null
        return runCatching {
            context.assets.open(asset).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }
}
