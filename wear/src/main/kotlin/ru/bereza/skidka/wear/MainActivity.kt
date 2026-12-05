package ru.bereza.skidka.wear

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.launch
import ru.bereza.sync.SyncedCard

/** Часы: список карт под круглый экран, крупный код, плитка и компликация. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CardStore.start(this)
        setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    WearApp()
                }
            }
        }
    }
}

@Composable
private fun WearApp() {
    val collection by CardStore.collection.collectAsState()
    var opened by remember { mutableStateOf<SyncedCard?>(null) }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // При открытии просим телефон прислать свежую копию: часы могли лежать
    // без связи, пока на телефоне добавляли карты.
    LaunchedEffect(Unit) { WearSyncClient.requestSync(context) }

    val cards = remember(collection) {
        collection.cards.sortedWith(
            compareByDescending<SyncedCard> { it.favorite }.thenBy { it.storeName }
        )
    }

    val current = opened
    when {
        current != null -> CardScreen(
            card = current,
            onBack = { opened = null }
        )

        cards.isEmpty() -> EmptyScreen(
            onRefresh = { scope.launch { WearSyncClient.requestSync(context) } }
        )

        else -> CardList(cards = cards, onOpen = { opened = it })
    }
}

@Composable
private fun CardList(cards: List<SyncedCard>, onOpen: (SyncedCard) -> Unit) {
    val context = LocalContext.current
    val state = rememberScalingLazyListState()

    ScreenScaffold(scrollState = state) {
        ScalingLazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 8.dp,
                vertical = 6.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    androidx.wear.compose.material3.Text(
                        text = "СкидКа",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            items(cards.size) { index ->
                val card = cards[index]
                Box(modifier = Modifier.fillMaxWidth()) {
                    CardRow(context = context, card = card, onClick = { onOpen(card) })
                }
            }
        }
    }
}

@Composable
private fun CardRow(context: android.content.Context, card: SyncedCard, onClick: () -> Unit) {
    val coversRevision by CardStore.coversRevision.collectAsState()
    val cover = remember(coversRevision, card.id) { loadCover(context, card.id) }

    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1C1C1E))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                modifier = Modifier
                    .width(36.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(7.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(card.colorArgb))
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            androidx.wear.compose.material3.Text(
                text = card.storeName,
                color = Color.White,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            androidx.wear.compose.material3.Text(
                text = maskNumber(card.codeValue),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp,
                maxLines = 1
            )
        }
        if (card.favorite) {
            androidx.wear.compose.material3.Text(
                text = "★",
                color = Color(0xFFFFC107),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun CardScreen(card: SyncedCard, onBack: () -> Unit) {
    val context = LocalContext.current
    val coversRevision by CardStore.coversRevision.collectAsState()
    val cover = remember(coversRevision, card.id) { loadCover(context, card.id) }
    val bitmap = remember(card) { renderBarcode(card.codeValue, card.codeFormat, 640, 240) }
    var fullscreen by remember { mutableStateOf(false) }

    KeepScreenOnAtMaxBrightness()

    if (fullscreen && bitmap != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .clickable { fullscreen = false },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "Штрихкод",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                contentScale = ContentScale.Fit
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 26.dp, end = 26.dp, top = 10.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        androidx.wear.compose.material3.Text(
            text = card.storeName,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                modifier = Modifier
                    .width(60.dp)
                    .height(37.dp)
                    .clip(RoundedCornerShape(9.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(4.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .clickable { fullscreen = true }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Штрихкод",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Fit
                )
            } else {
                androidx.wear.compose.material3.Text(
                    text = "Код не читается",
                    color = Color.Black,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        androidx.wear.compose.material3.Text(
            text = groupNumber(card.codeValue),
            color = Color.White,
            fontSize = 11.sp,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        androidx.wear.compose.material3.Text(
            text = "Назад",
            color = Color(0xFF64B5F6),
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1C1C1E))
                .clickable(onClick = onBack)
                .padding(horizontal = 16.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun EmptyScreen(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 30.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.wear.compose.material3.Text(
            text = "Карт пока нет",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        androidx.wear.compose.material3.Text(
            text = "Откройте СкидКа на телефоне — карты придут сами",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        androidx.wear.compose.material3.Text(
            text = "Обновить",
            color = Color(0xFF64B5F6),
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1C1C1E))
                .clickable(onClick = onRefresh)
                .padding(horizontal = 18.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CircularProgress(inProgress: Boolean) {
    if (inProgress) CircularProgressIndicator()
}

@Composable
private fun KeepScreenOnAtMaxBrightness() {
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>()
            .firstOrNull()
    } ?: return
    DisposableEffect(activity) {
        val window = activity.window
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val params = window.attributes
        val previous = params.screenBrightness
        params.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        window.attributes = params
        onDispose {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val restore = window.attributes
            restore.screenBrightness = previous
            window.attributes = restore
        }
    }
}

private fun maskNumber(value: String): String {
    val digits = value.filter { it.isLetterOrDigit() }
    return if (digits.length <= 4) digits else "•••• " + digits.takeLast(4)
}

private fun groupNumber(value: String): String {
    if (value.length <= 8) return value
    return value.chunked(4).joinToString(" ")
}

private fun loadCover(context: android.content.Context, cardId: String): ImageBitmap? {
    val file = CardStore.coverFile(context, cardId)
    if (!file.exists()) return null
    return runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
}

/** Рисует код через ZXing; используется и в приложении, и в плитке. */
internal fun renderBarcode(value: String, format: String, width: Int, height: Int): ImageBitmap? =
    runCatching {
        val barcodeFormat = when (format) {
            "EAN_13" -> BarcodeFormat.EAN_13
            "EAN_8" -> BarcodeFormat.EAN_8
            "UPC_A" -> BarcodeFormat.UPC_A
            "UPC_E" -> BarcodeFormat.UPC_E
            "CODE_39" -> BarcodeFormat.CODE_39
            "CODE_93" -> BarcodeFormat.CODE_93
            "ITF" -> BarcodeFormat.ITF
            "CODABAR" -> BarcodeFormat.CODABAR
            "QR_CODE" -> BarcodeFormat.QR_CODE
            "DATA_MATRIX" -> BarcodeFormat.DATA_MATRIX
            "PDF417" -> BarcodeFormat.PDF_417
            "AZTEC" -> BarcodeFormat.AZTEC
            else -> BarcodeFormat.CODE_128
        }
        val hints = mapOf(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix: BitMatrix = MultiFormatWriter().encode(value, barcodeFormat, width, height, hints)
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                pixels[y * matrix.width + x] =
                    if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val bitmap: Bitmap = Bitmap.createBitmap(
            pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888
        )
        bitmap.asImageBitmap()
    }.getOrNull()
