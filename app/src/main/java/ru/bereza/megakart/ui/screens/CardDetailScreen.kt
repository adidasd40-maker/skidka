package ru.bereza.megakart.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.barcode.BarcodeRenderer
import ru.bereza.megakart.data.db.BarcodeEntity
import ru.bereza.megakart.MegaKartApp
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.data.db.categoryEmoji
import ru.bereza.megakart.data.db.categoryTitle
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.GlassSurface
import ru.bereza.megakart.ui.components.LocalImage
import ru.bereza.megakart.ui.theme.paletteFor
import ru.bereza.megakart.util.Format
import java.io.File

/**
 * Экран карты: ключевые сведения и код сразу на виду, переход к крупному
 * штрихкоду — одно нажатие. Дополнительные коды переключаются здесь же.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun CardDetailScreen(
    card: CardWithDetails?,
    cardArt: ru.bereza.megakart.data.CardArtRepository,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onCustomArt: (String) -> Unit = {},
    onDelete: (String) -> Unit,
    onShare: (CardWithDetails) -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onSetPrimary: (String) -> Unit,
    onShowFullscreen: (BarcodeEntity) -> Unit,
    onChangeArtwork: (String?) -> Unit = {}
) {
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var selectedCodeId by remember(card?.card?.id) { mutableStateOf<String?>(null) }
    var photoToShow by remember { mutableStateOf<String?>(null) }
    var showArtPicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val appContainer = remember(context) { (context.applicationContext as MegaKartApp).container }
    val appSettings by appContainer.settingsRepository.settings
        .collectAsStateWithLifecycle(initialValue = ru.bereza.megakart.data.AppSettings())
    val showNumberOnBarcode = appSettings.showNumberOnBarcode

    if (card == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Карта не найдена")
        }
        return
    }

    val palette = paletteFor(card.card.paletteId)
    val selectedCode = card.barcodes.firstOrNull { it.id == selectedCodeId }
        ?: card.primaryBarcode

    AppBackground {
        // Выбор фирменного макета прямо с экрана карты.
        if (showArtPicker) {
            val artworks by androidx.compose.runtime.produceState(
                initialValue = emptyList<ru.bereza.megakart.data.CardArt>(),
                card.card.id
            ) {
                value = runCatching {
                    cardArt.forStore(card.card.storeId, card.card.storeName)
                }.getOrDefault(emptyList())
            }
            androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { showArtPicker = false }
            ) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                    Text(
                        "Макет карты",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(96.dp, 60.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onChangeArtwork(null)
                                            showArtPicker = false
                                        }
                                ) { NoArtworkThumb() }
                                Spacer(Modifier.height(4.dp))
                                Text("Без макета", fontSize = 11.sp)
                            }
                        }
                        items(artworks.distinctBy { it.assetPath }, key = { it.assetPath }) { art ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(96.dp, 60.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onChangeArtwork(art.assetPath)
                                            showArtPicker = false
                                        }
                                ) { ArtworkThumb(cardArt, art.assetPath) }
                                Spacer(Modifier.height(4.dp))
                                Text("Вариант ${art.variant}", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Row(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Контурная кнопка: единственный яркий акцент — «+» в навигации.
                    androidx.compose.material3.OutlinedButton(
                        onClick = { onEdit(card.card.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                        ),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Изменить карту")
                    }

                    // Меню переехало сюда из шапки: там дублировались действия.
                    Box {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { menu = true },
                            modifier = Modifier.height(52.dp).width(60.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                            ),
                            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "Ещё"
                            )
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Показать код крупно") },
                                onClick = { menu = false; selectedCode?.let(onShowFullscreen) },
                                leadingIcon = { Icon(Icons.Rounded.Fullscreen, null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Поделиться") },
                                onClick = { menu = false; onShare(card) },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Удалить") },
                                onClick = { menu = false; confirmDelete = true },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) }
                            )
                        }
                    }
                }
            },
            topBar = {
            TopAppBar(
                title = {
                    Text(
                        card.card.storeName,
                        maxLines = 1,
                        fontSize = 18.sp,
                        modifier = Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { onToggleFavorite(card.card.favorite) }) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = "Избранное",
                            tint = if (card.card.favorite) Color(0xFFFFB020)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                // Сначала код: у кассы он нужен чаще, чем обложка.
                BarcodePanel(
                    barcode = selectedCode,
                    showNumber = showNumberOnBarcode,
                    onShowFullscreen = { selectedCode?.let(onShowFullscreen) },
                    onMakePrimary = { selectedCode?.let { onSetPrimary(it.id) } },
                    isPrimary = selectedCode?.isPrimary == true,
                    multiple = card.barcodes.size > 1,
                    modifier = Modifier.fillParentMaxHeight(0.40f)
                )
            }

            item {
                // Воздух между кодом и обложкой.
                Spacer(Modifier.height(14.dp))
            }
            item {
                // Обложка карты — только изображение, без дублирования номера.
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .aspectRatio(1.58f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(palette.start, palette.end)))
                ) {
                    val customFile = ru.bereza.megakart.util.AppFiles.resolve(
                        context,
                        card.card.customArt
                    )
                    if (customFile != null) {
                        ru.bereza.megakart.ui.components.LocalImage(
                            file = customFile,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else if (card.card.artworkAsset != null) {
                        ru.bereza.megakart.ui.components.ArtworkImage(
                            repository = cardArt,
                            assetPath = card.card.artworkAsset,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            scrim = false
                        )
                    }
                }
            }

            if (card.barcodes.size > 1) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(card.barcodes, key = { it.id }) { barcode ->
                            val active = barcode.id == selectedCode?.id
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                                onClick = { selectedCodeId = barcode.id }
                            ) {
                                Text(
                                    text = barcode.label?.takeIf { it.isNotBlank() }
                                        ?: BarcodeFormats.title(barcode.format),
                                    fontSize = 12.sp,
                                    color = if (active) Color.White
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    GlassSurface(shape = RoundedCornerShape(20.dp), elevation = 6) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            // Название карты — «моя» или «жены»: показываем,
                            // только если пользователь его заполнил.
                            if (card.card.title.isNotBlank()) {
                                InfoRow("Название", card.card.title)
                            }
                            InfoRow("Категория", categoryTitle(card.card.categoryId))
                            InfoRow(
                                "Формат кода",
                                selectedCode?.let { BarcodeFormats.title(it.format) } ?: "—"
                            )
                            InfoRow(
                                "Номер карты",
                                selectedCode?.let { Format.groupNumber(it.rawValue) } ?: "—"
                            )
                            InfoRow("Добавлена", Format.date(card.card.createdAt))
                            InfoRow("Изменена", Format.dateTime(card.card.updatedAt))
                            if (card.card.notes.isNotBlank()) {
                                InfoRow("Заметка", card.card.notes)
                            }
                        }
                    }
                }
            }

            if (card.images.isNotEmpty()) {
                // Фотографии идём вертикальной лентой во всю ширину, как код и логотип.
                card.images.forEachIndexed { index, image ->
                    item(key = image.id) {
                        val file = ru.bereza.megakart.util.AppFiles.resolve(context, image.path)
                        if (file != null) {
                            Column(
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = if (index == 0) 10.dp else 0.dp,
                                    bottom = 10.dp
                                )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.58f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { photoToShow = image.path }
                                ) {
                                    ru.bereza.megakart.ui.components.LocalImage(
                                        file = file,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                if (card.images.size > 1) {
                                    Text(
                                        text = "Фотография ${index + 1}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить карту?") },
            text = { Text("Карта «${card.card.storeName}» будет удалена с этого устройства.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(card.card.id)
                    }
                ) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            }
        )
    }

    photoToShow?.let { path ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { photoToShow = null }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { photoToShow = null },
                contentAlignment = Alignment.Center
            ) {
                ru.bereza.megakart.util.AppFiles.resolve(context, path)?.let { file ->
                    ru.bereza.megakart.ui.components.LocalImage(
                        file = file,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    )
                }
            }
        }
    }
}

}

/**
 * Панель с кодом: занимает примерно половину экрана, чтобы кассиру было видно
 * издалека. Тап открывает полноэкранный режим.
 */
@Composable
private fun BarcodePanel(
    barcode: BarcodeEntity?,
    showNumber: Boolean,
    onShowFullscreen: () -> Unit,
    onMakePrimary: () -> Unit,
    isPrimary: Boolean,
    multiple: Boolean,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val widthPx = with(density) { (configuration.screenWidthDp - 64).dp.toPx().toInt() }
    val imageHeightPx = with(density) {
        (configuration.screenHeightDp * 0.34f).dp.toPx().toInt()
    }

    if (barcode == null) {
        GlassSurface(
            shape = RoundedCornerShape(18.dp),
            elevation = 6,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("У этой карты нет сохранённого кода")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Добавьте номер при редактировании",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val render = remember(barcode.id, barcode.rawValue, widthPx, imageHeightPx) {
        BarcodeRenderer.renderSharp(
            value = barcode.rawValue,
            formatId = barcode.format,
            availableWidthPx = widthPx,
            availableHeightPx = imageHeightPx
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onShowFullscreen)
                .padding(vertical = 16.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val bitmap = render.bitmap
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Штрихкод карты",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(
                    render.error ?: "Не удалось построить код",
                    color = Color(0xFFB3261E),
                    fontSize = 12.sp
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (showNumber && render.error != null) {
                    Text(
                        render.error,
                        color = Color(0xFF6A6580),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                if (showNumber) {
                    Text(
                        text = Format.groupNumber(barcode.rawValue),
                        color = Color(0xFF14121F),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (multiple && !isPrimary) {
                    TextButton(onClick = onMakePrimary) {
                        Text("Сделать основным", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {
        Text(
            label,
            modifier = Modifier.width(150.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}
