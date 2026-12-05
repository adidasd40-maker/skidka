package ru.bereza.megakart.ui.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleRegistry
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.ui.theme.MegaKartTheme
import java.util.concurrent.Executors

/**
 * Сканер кодов: камера, рамка наведения, фонарик, виброотклик и выбор
 * фотографии из галереи. Результат возвращается вызывающему экрану —
 * сохранение выполняется только после подтверждения пользователем.
 */
class ScannerActivity : ComponentActivity() {

    private var camera: Camera? = null
    private var handled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MegaKartTheme(darkTheme = true) {
                ScannerScreen(
                    onClose = { finish() },
                    onCode = { code -> finishWith(code) },
                    onTorchChanged = { enabled -> camera?.cameraControl?.enableTorch(enabled) },
                    onCameraReady = { cam -> camera = cam }
                )
            }
        }
    }

    private fun finishWith(code: DetectedCode) {
        if (handled) return
        handled = true
        vibrate()
        setResult(
            RESULT_OK,
            Intent()
                .putExtra(EXTRA_VALUE, code.value)
                .putExtra(EXTRA_FORMAT, code.formatId)
        )
        finish()
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    companion object {
        const val EXTRA_VALUE = "extra_value"
        const val EXTRA_FORMAT = "extra_format"
    }
}


/** Формат по длине номера: подсказка для ручного ввода. */
private fun guessManualFormat(value: String): String = when {
    value.length == 13 && value.all { it.isDigit() } -> "EAN_13"
    value.length == 12 && value.all { it.isDigit() } -> "UPC_A"
    value.length == 8 && value.all { it.isDigit() } -> "EAN_8"
    else -> "CODE_128"
}

@Composable
private fun ScannerScreen(
    onClose: () -> Unit,
    onCode: (DetectedCode) -> Unit,
    onTorchChanged: (Boolean) -> Unit,
    onCameraReady: (Camera) -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torch by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var manualInput by remember { mutableStateOf(false) }
    var manualValue by remember { mutableStateOf("") }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val scope = CoroutineScope(Dispatchers.IO)
            scope.launch {
                val codes = CodeScanner.scanImage(context, uri)
                if (codes.isNotEmpty()) {
                    onCode(codes.first())
                } else {
                    error = "На фотографии не найден код. Попробуйте другое изображение."
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasPermission) {
            CameraPreview(
                onCode = onCode,
                onCameraReady = onCameraReady,
                onError = { error = it }
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Для сканирования карты нужен доступ к камере",
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Разрешить доступ")
                }
            }
        }

        // Затемнение вокруг области наведения.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.86f)
                .height(220.dp)
                .border(2.dp, Color.White, RoundedCornerShape(18.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.Start
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color.White)
            }
        }


    if (manualInput) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { manualInput = false },
            title = { Text("Номер карты") },
            text = {
                Column {
                    Text(
                        "Введите номер с карты. Формат кода подберём по длине: " +
                            "13 цифр — EAN-13, 12 — UPC-A, 8 — EAN-8, иначе Code 128.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = manualValue,
                        onValueChange = { manualValue = it },
                        label = { Text("Номер") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = manualValue.filter { !it.isWhitespace() }
                        if (value.isNotBlank()) {
                            manualInput = false
                            onCode(DetectedCode(value, guessManualFormat(value), 0))
                        }
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { manualInput = false }) { Text("Отмена") }
            }
        )
    }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Кнопки под окном сканера: дотягиваются большим пальцем на любом экране.
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                ScanActionButton(
                    icon = if (torch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    description = "Фонарик",
                    onClick = {
                        torch = !torch
                        onTorchChanged(torch)
                    }
                )
                ScanActionButton(
                    icon = Icons.Rounded.PhotoLibrary,
                    description = "Из галереи",
                    onClick = {
                        galleryLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }
                )
                ScanActionButton(
                    icon = Icons.Rounded.Keyboard,
                    description = "Ввести номер вручную",
                    onClick = {
                        manualValue = ""
                        manualInput = true
                    }
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = error ?: "Держите карту ровно, ближе к центру рамки",
                color = Color.White,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    "Поддерживаются EAN, UPC, Code 39/93/128, ITF, QR, Data Matrix, PDF417, Aztec",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Круглая кнопка сканера: фонарик и галерея в нижней зоне. */
@Composable
private fun ScanActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun CameraPreview(
    onCode: (DetectedCode) -> Unit,
    onCameraReady: (Camera) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analyzer = remember { BarcodeAnalyzer(onCode) }
    val cameraState = remember { mutableStateOf<Camera?>(null) }

    DisposableEffect(Unit) {
        var provider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, analyzer) }
                provider?.unbindAll()
                val cam = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                if (cam == null) {
                    onError("Не удалось включить камеру")
                } else {
                    cameraState.value = cam
                    // Автофокус по центру сразу после старта.
                    runCatching {
                        val point = previewView.meteringPointFactory
                            .createPoint(previewView.width / 2f, previewView.height / 2f)
                        cam.cameraControl.startFocusAndMetering(
                            FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            ).build()
                        )
                    }
                    onCameraReady(cam)
                }
            } catch (t: Throwable) {
                onError("Камера недоступна: ${t.message}")
            }
        }, mainExecutor)

        onDispose {
            runCatching { provider?.unbindAll() }
            analysisExecutor.shutdown()
            analyzer.close()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val camera = cameraState.value ?: return@detectTapGestures
                    runCatching {
                        val point = previewView.meteringPointFactory
                            .createPoint(offset.x, offset.y)
                        camera.cameraControl.startFocusAndMetering(
                            FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            ).setAutoCancelDuration(2, java.util.concurrent.TimeUnit.SECONDS).build()
                        )
                    }
                }
            }
    )
}

@OptIn(ExperimentalGetImage::class)
private class BarcodeAnalyzer(
    private val onDetected: (DetectedCode) -> Unit
) : ImageAnalysis.Analyzer {

    private val scanner = CodeScanner.createScanner()
    private var lastValue: String? = null
    private var lastTime = 0L

    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val code = barcodes.mapNotNull { it.toDetected() }.firstOrNull()
                if (code != null) {
                    val now = System.currentTimeMillis()
                    if (code.value != lastValue || now - lastTime > 1200) {
                        lastValue = code.value
                        lastTime = now
                        onDetected(code)
                    }
                }
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    fun close() {
        runCatching { scanner.close() }
    }
}

/** Вспомогательная подпись формата для сообщений. */
fun DetectedCode.formatTitle(): String = BarcodeFormats.title(formatId)
