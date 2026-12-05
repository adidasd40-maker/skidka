package ru.bereza.megakart.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Форма обрезки обложки. */
enum class CropShape(val title: String) {
    CARD("Карта"),
    CIRCLE("Круг")
}

/**
 * Редактор обложки: масштаб и положение картинки плюс форма обрезки.
 * Результат сохраняется как обычное изображение карты.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverCropScreen(
    initialImage: Bitmap?,
    onBack: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    var source by remember { mutableStateOf(initialImage) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var shape by remember { mutableStateOf(CropShape.CARD) }
    var frameSize by remember { mutableStateOf(IntSize.Zero) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            source = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    android.graphics.BitmapFactory.decodeStream(input)
                }
            }.getOrNull()
            scale = 1f
            offset = Offset.Zero
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Обрезка обложки", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val bitmap = source
                            if (bitmap != null && frameSize.width > 0) {
                                onApply(
                                    CropRenderer.render(
                                        source = bitmap,
                                        scale = scale,
                                        offset = offset,
                                        frameWidthPx = frameSize.width,
                                        frameHeightPx = frameSize.height,
                                        shape = shape
                                    )
                                )
                            }
                        }
                    ) { Text("Сохранить", fontSize = 15.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    "Двигайте картинку пальцем и меняйте масштаб щипком. " +
                        "Видно ровно то, что попадёт на карту.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                CropPreview(
                    bitmap = source,
                    scale = scale,
                    offset = offset,
                    shape = shape,
                    onSize = { frameSize = it },
                    onPan = { pan -> offset += pan },
                    onZoom = { zoom -> scale = (scale * zoom).coerceIn(1f, 6f) }
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickButton("Своё фото", Modifier.weight(1f)) {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    PickButton("Сбросить", Modifier.weight(1f)) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Форма", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CropShape.entries.forEach { option ->
                                ShapeChip(
                                    title = option.title,
                                    selected = shape == option,
                                    modifier = Modifier.weight(1f)
                                ) { shape = option }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickButton(title: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.height(46.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(title, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ShapeChip(title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            title,
            fontSize = 12.sp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


/**
 * Кадрирование выбранного фото в диалоге: масштаб, смещение и форма.
 * Используется при выборе «Своего фото» как макета карты.
 */
@Composable
fun CropEditorDialog(
    source: android.graphics.Bitmap,
    onApply: (android.graphics.Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var shape by remember { mutableStateOf(CropShape.CARD) }
    var frameSize by remember { mutableStateOf(IntSize.Zero) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Кадрирование", fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Двигайте фото пальцем и меняйте масштаб щипком.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                CropPreview(
                    bitmap = source,
                    scale = scale,
                    offset = offset,
                    shape = shape,
                    onSize = { frameSize = it },
                    onPan = { pan -> offset += pan },
                    onZoom = { zoom -> scale = (scale * zoom).coerceIn(1f, 6f) }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CropShape.entries.forEach { option ->
                        ShapeChip(
                            title = option.title,
                            selected = shape == option,
                            modifier = Modifier.weight(1f)
                        ) { shape = option }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Отмена")
                    }
                    androidx.compose.material3.Button(
                        onClick = {
                            if (frameSize.width > 0) {
                                onApply(
                                    CropRenderer.render(
                                        source = source,
                                        scale = scale,
                                        offset = offset,
                                        frameWidthPx = frameSize.width,
                                        frameHeightPx = frameSize.height,
                                        shape = shape
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Применить") }
                }
            }
        }
    }
}


/**
 * Предпросмотр кадрирования. Для круга используем вписанный квадрат,
 * иначе на широкой рамке маска превращалась в овал.
 */
@Composable
private fun CropPreview(
    bitmap: android.graphics.Bitmap?,
    scale: Float,
    offset: Offset,
    shape: CropShape,
    onSize: (IntSize) -> Unit,
    onPan: (Offset) -> Unit,
    onZoom: (Float) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.58f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onSizeChanged(onSize)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    onZoom(zoom)
                    onPan(pan)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val side = if (shape == CropShape.CIRCLE) maxHeight else null
        Box(
            modifier = if (side != null) {
                Modifier.size(side).clip(CircleShape)
            } else {
                Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))
            }
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Предпросмотр",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Нет картинки", fontSize = 13.sp)
                }
            }
        }
    }
}

private fun CropShape.clipShape() = when (this) {
    CropShape.CIRCLE -> CircleShape
    CropShape.CARD -> RoundedCornerShape(22.dp)
}

/** Переносит то, что видно в рамке, в готовый битмап с выбранной маской. */
object CropRenderer {

    private const val OUT_WIDTH = 1200
    private const val OUT_HEIGHT = 760

    fun render(
        source: Bitmap,
        scale: Float,
        offset: Offset,
        frameWidthPx: Int,
        frameHeightPx: Int,
        shape: CropShape
    ): Bitmap {
        val width = OUT_WIDTH
        val height = OUT_HEIGHT
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val ratio = width.toFloat() / frameWidthPx.coerceAtLeast(1)
        val userScale = scale
        val base = maxOf(width.toFloat() / source.width, height.toFloat() / source.height) * userScale
        val drawWidth = source.width * base
        val drawHeight = source.height * base
        val left = (width - drawWidth) / 2f + offset.x * ratio
        val top = (height - drawHeight) / 2f + offset.y * ratio

        val srcRect = Rect(0, 0, source.width, source.height)
        val dstRect = RectF(left, top, left + drawWidth, top + drawHeight)
        canvas.drawBitmap(source, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))

        // Маска формы: всё, что вне неё, становится прозрачным.
        val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(mask)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        when (shape) {
            CropShape.CIRCLE -> {
                val diameter = minOf(width, height).toFloat()
                maskCanvas.drawCircle(width / 2f, height / 2f, diameter / 2f, paint)
            }
            CropShape.CARD -> maskCanvas.drawRoundRect(rect, 44f, 44f, paint)
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val resultCanvas = Canvas(result)
        resultCanvas.drawBitmap(output, 0f, 0f, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        }
        resultCanvas.drawBitmap(mask, 0f, 0f, maskPaint)

        output.recycle()
        mask.recycle()
        return result
    }
}
