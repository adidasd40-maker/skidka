package ru.bereza.megakart.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Палитра «МегаКарт» по спецификации стеклянного интерфейса.
 * Все цвета собраны здесь; экраны не задают собственных значений.
 */

// Тёмная тема — нейтральный графитово-серый фон без синего оттенка
val DarkBackground = Color(0xFF060606)
val DarkBackgroundSecondary = Color(0xFF1F1F24)
val DarkSurfaceVariant = Color(0xFF1F1F24)
val DarkGlass = Color(0xFF1F1F24)
val DarkGlassStrong = Color(0xFF1F1F24)
val DarkGlassBorder = Color(0xFF1F1F24)
val DarkText = Color(0xFFF5F5F7)
val DarkTextSecondary = Color(0xFFB4B4BC)
val DarkTextMuted = Color(0xFF8B8B93)
val DarkAccent = Color(0xFF3986F6)
val DarkAccentPressed = Color(0xFF65A5FF)
val DarkDivider = Color(0x24FFFFFF)

// Светлая тема
val LightBackground = Color(0xFFF1F3F7)
val LightBackgroundSecondary = Color(0xFFE7EAF1)
val LightGlass = Color(0xFFFFFFFF)
val LightGlassStrong = Color(0xFFFFFFFF)
val LightGlassBorder = Color(0xFFFFFFFF)
val LightText = Color(0xFF172033)
val LightTextSecondary = Color(0xFF657187)
val LightTextMuted = Color(0xFF8994A5)
val LightAccent = Color(0xFF176FE5)
val LightAccentPressed = Color(0xFF0C5FCB)
val LightDivider = Color(0x20172033)

// Служебные цвета
val SuccessGreen = Color(0xFF36B37E)
val SuccessGreenLight = Color(0xFF168A5B)
val WarningAmber = Color(0xFFF4B544)
val ErrorRed = Color(0xFFFF6675)
val ErrorRedLight = Color(0xFFD9364C)

val BrandViolet = Color(0xFF6C3BFF)
val BrandBlue = Color(0xFF3986F6)

/** Палитра оформления карточек, если фирменный макет не выбран. */
data class CardPalette(val id: String, val start: Color, val end: Color, val onColor: Color = Color.White)

val cardPalettes: List<CardPalette> = listOf(
    CardPalette("violet", Color(0xFF6C3BFF), Color(0xFF2E5BFF)),
    CardPalette("crimson", Color(0xFFF2545B), Color(0xFFC7264E)),
    CardPalette("ocean", Color(0xFF1C7ED6), Color(0xFF0BA5B8)),
    CardPalette("forest", Color(0xFF2F9E44), Color(0xFF14532D)),
    CardPalette("sunset", Color(0xFFFF9F1C), Color(0xFFE8590C)),
    CardPalette("plum", Color(0xFFAE3EC9), Color(0xFF6C2BD9)),
    CardPalette("slate", Color(0xFF495057), Color(0xFF212529)),
    CardPalette("teal", Color(0xFF0CA678), Color(0xFF087F5B))
)

fun paletteFor(id: String?): CardPalette = cardPalettes.firstOrNull { it.id == id } ?: cardPalettes.first()
