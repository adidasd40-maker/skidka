package ru.bereza.megakart.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Токены поверхностей Quiet Tech: спокойные непрозрачные слои,
 * различающиеся тоном, без стеклянных размытий.
 */
data class GlassTokens(
    val surface: Color,
    val surfaceStrong: Color,
    val border: Color,
    val divider: Color,
    val textMuted: Color,
    val backgroundSecondary: Color,
    val isDark: Boolean
)

val LocalGlass = staticCompositionLocalOf {
    GlassTokens(
        surface = Tokens.Dark.surface,
        surfaceStrong = Tokens.Dark.surfaceContainer,
        border = Tokens.Dark.outlineVariant,
        divider = Tokens.Dark.outlineVariant,
        textMuted = Tokens.Dark.onSurfaceVariant,
        backgroundSecondary = Tokens.Dark.surfaceLow,
        isDark = true
    )
}

private val DarkScheme = darkColorScheme(
    primary = Tokens.Dark.primary,
    onPrimary = Tokens.Dark.onPrimary,
    primaryContainer = Tokens.Dark.primaryContainer,
    onPrimaryContainer = Tokens.Dark.onPrimaryContainer,
    secondary = Tokens.Dark.secondary,
    onSecondary = Tokens.Dark.background,
    secondaryContainer = Tokens.Dark.surfaceContainer,
    onSecondaryContainer = Tokens.Dark.onSurface,
    background = Tokens.Dark.background,
    onBackground = Tokens.Dark.onSurface,
    surface = Tokens.Dark.surface,
    onSurface = Tokens.Dark.onSurface,
    surfaceVariant = Tokens.Dark.surfaceContainer,
    onSurfaceVariant = Tokens.Dark.onSurfaceVariant,
    surfaceContainer = Tokens.Dark.surfaceContainer,
    surfaceContainerHigh = Tokens.Dark.surfaceContainerHigh,
    surfaceContainerLow = Tokens.Dark.surfaceLow,
    outline = Tokens.Dark.outline,
    outlineVariant = Tokens.Dark.outlineVariant,
    error = Tokens.Dark.error,
    onError = Tokens.Dark.background
)

private val LightScheme = lightColorScheme(
    primary = Tokens.Light.primary,
    onPrimary = Tokens.Light.onPrimary,
    primaryContainer = Tokens.Light.primaryContainer,
    onPrimaryContainer = Tokens.Light.onPrimaryContainer,
    secondary = Tokens.Light.secondary,
    onSecondary = Color.White,
    secondaryContainer = Tokens.Light.primaryContainer,
    onSecondaryContainer = Tokens.Light.onPrimaryContainer,
    background = Tokens.Light.background,
    onBackground = Tokens.Light.onSurface,
    surface = Tokens.Light.surface,
    onSurface = Tokens.Light.onSurface,
    surfaceVariant = Tokens.Light.surfaceContainer,
    onSurfaceVariant = Tokens.Light.onSurfaceVariant,
    surfaceContainer = Tokens.Light.surfaceContainer,
    surfaceContainerHigh = Tokens.Light.surfaceContainerHigh,
    surfaceContainerLow = Tokens.Light.surfaceLow,
    outline = Tokens.Light.outline,
    outlineVariant = Tokens.Light.outlineVariant,
    error = Tokens.Light.error,
    onError = Color.White
)

@Composable
fun MegaKartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val glass = if (darkTheme) {
        GlassTokens(
            surface = Tokens.Dark.surface,
            surfaceStrong = Tokens.Dark.surfaceContainer,
            border = Tokens.Dark.outlineVariant,
            divider = Tokens.Dark.outlineVariant,
            textMuted = Tokens.Dark.onSurfaceVariant,
            backgroundSecondary = Tokens.Dark.surfaceLow,
            isDark = true
        )
    } else {
        GlassTokens(
            surface = Tokens.Light.surface,
            surfaceStrong = Tokens.Light.surfaceContainer,
            border = Tokens.Light.outlineVariant,
            divider = Tokens.Light.outlineVariant,
            textMuted = Tokens.Light.onSurfaceVariant,
            backgroundSecondary = Tokens.Light.surfaceLow,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
    }

    CompositionLocalProvider(
        LocalGlass provides glass,
        LocalContentColor provides scheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MegaKartTypography,
            content = content
        )
    }
}
