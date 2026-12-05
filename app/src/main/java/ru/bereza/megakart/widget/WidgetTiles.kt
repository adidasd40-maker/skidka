package ru.bereza.megakart.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import ru.bereza.megakart.ui.theme.paletteFor

/** Данные карты для отрисовки плитки виджета. */
data class WidgetCard(
    val id: String,
    val name: String,
    val cover: Bitmap?,
    val paletteId: String
)

/**
 * Рисует плитки виджета целиком в битмап: фирменный цвет на всю ячейку,
 * логотип по центру, название поверх затемнения снизу.
 */
object WidgetTiles {

    private const val CORNER_DP = 16f

    fun cardTile(context: Context, card: WidgetCard, widthPx: Int, heightPx: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        var width = widthPx.coerceAtLeast(48)
        var height = heightPx.coerceAtLeast(48)

        // В ячейке, которая выше пропорции карты (1.585), оставляем карту
        // картой: ужимаем высоту и центрируем, чтобы не было «полоски».
        val maxHeight = (width / 1.585f).toInt()
        if (height > maxHeight) height = maxHeight.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = CORNER_DP * density

        val clip = android.graphics.Path().apply {
            addRoundRect(
                RectF(0f, 0f, width.toFloat(), height.toFloat()),
                radius, radius, android.graphics.Path.Direction.CW
            )
        }
        canvas.save()
        canvas.clipPath(clip)

        val cover = card.cover
        if (cover != null) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = dominantColor(cover)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
            drawContain(canvas, cover, width, height, density)
        } else {
            val palette = paletteFor(card.paletteId)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                palette.start.toArgb(), palette.end.toArgb(), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }

        // Если есть готовая обложка, название на ней уже есть — второй раз не рисуем.
        if (cover != null) {
            canvas.restore()
            return bitmap
        }

        val scrimHeight = height * 0.52f
        val scrim = Paint(Paint.ANTI_ALIAS_FLAG)
        scrim.shader = LinearGradient(
            0f, height - scrimHeight, 0f, height.toFloat(),
            intArrayOf(Color.TRANSPARENT, 0xB3000000.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, height - scrimHeight, width.toFloat(), height.toFloat(), scrim)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(3f * density, 0f, 1f * density, 0x99000000.toInt())
        }
        val padding = 10f * density
        val available = width - padding * 2
        val full = card.name.ifBlank { "Карта" }
        var label = full
        while (text.measureText(label) > available && label.length > 4) {
            label = label.dropLast(2)
        }
        if (label != full) label = label.trimEnd() + "…"
        canvas.drawText(label, padding, height - 10f * density, text)

        canvas.restore()
        return bitmap
    }

    /** Ячейка «Добавить»: приглушённая, чтобы отличалась от ярких карт. */
    fun addTile(context: Context, widthPx: Int, heightPx: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        val width = widthPx.coerceAtLeast(48)
        val height = heightPx.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = CORNER_DP * density
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
        canvas.drawRoundRect(rect, radius, radius, fill)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
            color = 0x66FFFFFF
        }
        canvas.drawRoundRect(rect, radius, radius, stroke)

        val plus = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("+", width / 2f, height * 0.52f, plus)

        val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = 13f * density
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("Добавить", width / 2f, height - 10f * density, caption)
        return bitmap
    }

    /** Средний цвет по краям обложки — им заливаем фон ячейки. */
    private fun dominantColor(bitmap: Bitmap): Int {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 4 || h < 4) return Color.DKGRAY
        val points = listOf(
            2 to 2, (w - 3) to 2, 2 to (h - 3), (w - 3) to (h - 3),
            (w / 2) to 2, (w / 2) to (h - 3), 2 to (h / 2), (w - 3) to (h / 2)
        )
        var r = 0L
        var g = 0L
        var b = 0L
        points.forEach { (x, y) ->
            val c = bitmap.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1))
            r += Color.red(c)
            g += Color.green(c)
            b += Color.blue(c)
        }
        val n = points.size
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    /** Вписывает обложку целиком, оставляя поля по краям. */
    private fun drawContain(canvas: Canvas, bitmap: Bitmap, width: Int, height: Int, density: Float) {
        val padding = 6f * density
        val boxWidth = width - padding * 2
        val boxHeight = height - padding * 2
        val scale = minOf(boxWidth / bitmap.width, boxHeight / bitmap.height)
        val drawWidth = bitmap.width * scale
        val drawHeight = bitmap.height * scale
        val left = (width - drawWidth) / 2f
        val top = (height - drawHeight) / 2f
        val dst = RectF(left, top, left + drawWidth, top + drawHeight)
        canvas.drawBitmap(bitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
