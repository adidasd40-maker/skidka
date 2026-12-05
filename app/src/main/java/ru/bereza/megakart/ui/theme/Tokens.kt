package ru.bereza.megakart.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Токены дизайн-системы Quiet Tech × Bento Grid × Material 3.
 *
 * Значения взяты из design_tokens.json ТЗ 1.0. Экраны не задают цвета
 * напрямую — только через эти токены или MaterialTheme.
 */
object Tokens {

    object Light {
        val primary = Color(0xFF286FD6)
        val onPrimary = Color(0xFFFFFFFF)
        val primaryContainer = Color(0xFFDCE9FF)
        val onPrimaryContainer = Color(0xFF123B78)
        val secondary = Color(0xFF58677D)
        val background = Color(0xFFF1F1F3)
        val surface = Color(0xFFFFFFFF)
        val surfaceLow = Color(0xFFF8F9FB)
        val surfaceContainer = Color(0xFFEEF1F5)
        val surfaceContainerHigh = Color(0xFFE8ECF2)
        val onSurface = Color(0xFF202938)
        val onSurfaceVariant = Color(0xFF667286)
        val outline = Color(0xFFC8D0DC)
        val outlineVariant = Color(0xFFFFFFFF)
        val success = Color(0xFF269B69)
        val warning = Color(0xFFB7791F)
        val error = Color(0xFFBA3D45)
    }

    object Dark {
        val primary = Color(0xFF8DB8FF)
        val onPrimary = Color(0xFF123B78)
        val primaryContainer = Color(0xFF214F91)
        val onPrimaryContainer = Color(0xFFDCE9FF)
        val secondary = Color(0xFFB5C3D7)
        val background = Color(0xFF151E27)
        val surface = Color(0xFF1D2733)
        val surfaceLow = Color(0xFF19202B)
        val surfaceContainer = Color(0xFF252E3B)
        val surfaceContainerHigh = Color(0xFF303B4A)
        val onSurface = Color(0xFFE7ECF4)
        val onSurfaceVariant = Color(0xFFAAB5C5)
        val outline = Color(0xFF596779)
        val outlineVariant = Color(0xFF1D2733)
        val success = Color(0xFF70D3A4)
        val warning = Color(0xFFE8B65E)
        val error = Color(0xFFFFB4AB)
    }

    /** Радиусы из ТЗ: xs 8, sm 12, md 16, lg 22, xl 28. */
    object Radius {
        const val xs = 8
        const val sm = 12
        const val md = 16
        const val lg = 22
        const val xl = 28
    }

    /** Шаг сетки: 4, 8, 12, 16, 20, 24, 32, 40, 48. */
    object Spacing {
        const val one = 4
        const val two = 8
        const val three = 12
        const val four = 16
        const val five = 20
        const val six = 24
        const val eight = 32
    }

    /** Длительности анимаций, мс. */
    object Motion {
        const val short = 120
        const val medium = 220
        const val long = 320
    }
}
