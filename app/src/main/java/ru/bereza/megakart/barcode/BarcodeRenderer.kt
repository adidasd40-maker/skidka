package ru.bereza.megakart.barcode

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import kotlin.math.max
import kotlin.math.min

/**
 * Генерация изображения кода по сохранённому значению. Значение не меняется:
 * если код в выбранном формате не кодируется, возвращается понятная ошибка.
 */
object BarcodeRenderer {

    data class Result(
        val bitmap: Bitmap?,
        val error: String? = null,
        val usedFormat: String? = null
    )

    fun render(
        value: String,
        formatId: String,
        targetWidthPx: Int,
        targetHeightPx: Int,
        foreground: Int = Color.BLACK,
        background: Int = Color.WHITE
    ): Result {
        if (value.isBlank()) return Result(null, "Номер карты пуст")
        val format = BarcodeFormats.info(formatId)
        val zxing = format.zxing ?: return Result(null, "Формат ${format.title} не поддерживается")

        val width = max(targetWidthPx, 64)
        val height = max(targetHeightPx, 64)
        val hints = hashMapOf<EncodeHintType, Any>(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )

        // Линейные форматы (Code 128, EAN, ITF) не умеют кириллицу: ZXing падает
        // с ASCII-ошибкой. Для таких номеров сразу показываем QR-код.
        val hasNonAscii = value.any { it.code > 127 }
        if (hasNonAscii && !BarcodeFormats.isTwoDimensional(formatId)) {
            // Как и «Море карт»: кириллицу показываем двухмерным кодом,
            // который умеет байтовый режим. Сначала PDF417, затем QR.
            for (fallback in listOf("PDF417", "QR_CODE")) {
                val target = BarcodeFormats.info(fallback).zxing ?: continue
                val encoded = runCatching {
                    MultiFormatWriter().encode(value, target, width, height, hints)
                }.getOrNull() ?: continue
                return Result(
                    toBitmap(encoded, foreground, background),
                    "В номере есть кириллица — линейный код её не поддерживает, " +
                        "поэтому показан ${BarcodeFormats.info(fallback).title}",
                    fallback
                )
            }
        }

        runCatching {
            val matrix = MultiFormatWriter().encode(value, zxing, width, height, hints)
            return Result(toBitmap(matrix, foreground, background), null, format.id)
        }.onFailure { error ->
            // Запасной вариант только для отображения: тот же номер как Code 128,
            // чтобы пользователь всё же мог предъявить карту.
            if (zxing != BarcodeFormat.CODE_128) {
                runCatching {
                    val matrix = MultiFormatWriter().encode(
                        value,
                        BarcodeFormat.CODE_128,
                        width,
                        height,
                        hints
                    )
                    return Result(
                        toBitmap(matrix, foreground, background),
                        "Код ${format.title} не удалось построить: ${error.message}. " +
                            "Показан как Code 128 — проверьте номер или выберите другой формат.",
                        "CODE_128"
                    )
                }
            }
            return Result(null, "Код не удалось построить: ${error.message}")
        }
        return Result(null, "Код не удалось построить")
    }

    /**
     * Подбор размеров: двумерный код делается квадратным, линейный — широким и
     * невысоким, чтобы полосы оставались целыми пикселями и считывались сканером.
     */
    fun renderSharp(
        value: String,
        formatId: String,
        availableWidthPx: Int,
        availableHeightPx: Int,
        foreground: Int = Color.BLACK,
        background: Int = Color.WHITE
    ): Result {
        if (BarcodeFormats.isTwoDimensional(formatId)) {
            val side = min(availableWidthPx, availableHeightPx).coerceAtLeast(160)
            return render(value, formatId, side, side, foreground, background)
        }
        val height = availableHeightPx
            .coerceAtMost((availableWidthPx * 0.4f).toInt())
            .coerceAtLeast(120)
        return render(value, formatId, availableWidthPx.coerceAtLeast(240), height, foreground, background)
    }

    private fun toBitmap(matrix: BitMatrix, foreground: Int, background: Int): Bitmap {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) foreground else background
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
