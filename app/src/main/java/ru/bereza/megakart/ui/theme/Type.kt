package ru.bereza.megakart.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Типографика по спецификации: заголовок экрана 24 sp, заголовок блока 18 sp,
 * название карты 16 sp полужирным, основной текст 14–16 sp, подписи 12–13 sp.
 */
private val Base = FontFamily.Default

val MegaKartTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = Base, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold
    ),
    headlineMedium = TextStyle(
        fontFamily = Base, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold
    ),
    headlineSmall = TextStyle(
        fontFamily = Base, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontFamily = Base, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontFamily = Base, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontFamily = Base, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(fontFamily = Base, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Base, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Base, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(
        fontFamily = Base, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontFamily = Base, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontFamily = Base, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium
    )
)
