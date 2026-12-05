package ru.bereza.megakart.ui.barcode

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.flow.first
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.barcode.BarcodeRenderer
import ru.bereza.megakart.ui.theme.MegaKartTheme

/**
 * Полноэкранное предъявление кода: максимальный размер, высокий контраст,
 * повышенная яркость и запрет затухания экрана. Рекламы и сетевых запросов нет.
 */
class FullscreenBarcodeActivity : ComponentActivity() {

    private var previousBrightness = -1f

    override fun onResume() {
        super.onResume()
        val container = (application as ru.bereza.megakart.MegaKartApp).container
        ru.bereza.megakart.util.NfcPauseManager.apply(
            this,
            container.settingsRepository.cached.nfcPause
        )
    }

    override fun onPause() {
        super.onPause()
        ru.bereza.megakart.util.NfcPauseManager.disable(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val value = intent.getStringExtra(EXTRA_VALUE).orEmpty()
        val format = intent.getStringExtra(EXTRA_FORMAT) ?: "CODE_128"
        val showNumber = intent.getBooleanExtra(EXTRA_SHOW_NUMBER, true)

        // Настройки из «Внешний вид»: яркость и блокировка экрана включаются
        // только если пользователь их не отключил.
        val settings = runCatching {
            kotlinx.coroutines.runBlocking {
                (application as ru.bereza.megakart.MegaKartApp).container
                    .settingsRepository.settings.first()
            }
        }.getOrNull()

        val boostBrightness = settings?.boostBrightness ?: true
        val keepScreenOn = settings?.keepScreenOn ?: true

        previousBrightness = window.attributes.screenBrightness
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (boostBrightness) {
            window.attributes = window.attributes.apply { screenBrightness = 1f }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        if (value.isBlank()) {
            finish()
            return
        }

        setContent {
            MegaKartTheme(darkTheme = false) {
                FullscreenBarcodeScreen(
                    title = title,
                    value = value,
                    format = format,
                    showNumber = showNumber,
                    onClose = { finish() },
                    onRotate = { rotate() }
                )
            }
        }
    }

    private fun rotate() {
        requestedOrientation =
            if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        window.attributes = window.attributes.apply { screenBrightness = previousBrightness }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_VALUE = "extra_value"
        const val EXTRA_FORMAT = "extra_format"
        const val EXTRA_SHOW_NUMBER = "extra_show_number"
    }
}

@Composable
private fun FullscreenBarcodeScreen(
    title: String,
    value: String,
    format: String,
    showNumber: Boolean,
    onClose: () -> Unit,
    onRotate: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    val density = androidx.compose.ui.platform.LocalDensity.current
    val widthPx = with(density) { configuration.screenWidthDp.dp.toPx().toInt() }
    val heightPx = with(density) { configuration.screenHeightDp.dp.toPx().toInt() }

    val render = remember(value, format, isLandscape) {
        BarcodeRenderer.renderSharp(
            value = value,
            formatId = format,
            availableWidthPx = if (isLandscape) (widthPx * 0.82f).toInt() else (widthPx * 0.94f).toInt(),
            availableHeightPx = (heightPx * if (isLandscape) 0.7f else 0.55f).toInt()
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title.ifBlank { "Карта" },
                color = Color(0xFF14121F),
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Покажите код кассиру",
                color = Color(0xFF6A6580),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(if (isLandscape) 12.dp else 24.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = render.bitmap
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Штрихкод карты",
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = render.error ?: "Не удалось построить код",
                            color = Color(0xFFB3261E),
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = value,
                            color = Color(0xFF14121F),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (showNumber) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = value,
                    color = Color(0xFF14121F),
                    fontFamily = FontFamily.Monospace,
                    fontSize = if (isLandscape) 18.sp else 22.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = BarcodeFormats.title(format),
                    color = Color(0xFF6A6580),
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        IconButton(
            onClick = onRotate,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
        ) {
            Icon(Icons.Rounded.ScreenRotation, contentDescription = "Повернуть", tint = Color(0xFF6A6580))
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color(0xFF6A6580))
        }
    }
}
