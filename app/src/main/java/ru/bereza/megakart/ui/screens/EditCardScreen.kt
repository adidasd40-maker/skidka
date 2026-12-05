package ru.bereza.megakart.ui.screens

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.delay
import android.app.DatePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.data.CodeDraft
import ru.bereza.megakart.data.db.categoryEmoji
import ru.bereza.megakart.data.db.categoryTitle
import ru.bereza.megakart.data.db.defaultCategories
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.ArtworkImage
import ru.bereza.megakart.ui.components.GlassSurface
import ru.bereza.megakart.ui.components.LocalImage
import ru.bereza.megakart.ui.components.SectionHeader
import ru.bereza.megakart.ui.components.UriImage
import ru.bereza.megakart.ui.scan.DetectedCode
import ru.bereza.megakart.ui.scan.ScannerActivity
import ru.bereza.megakart.ui.theme.cardPalettes
import ru.bereza.megakart.ui.vm.EditState
import ru.bereza.megakart.util.Format
import java.io.File
import java.util.Calendar

/**
 * Создание и редактирование карты: магазин, название, один или несколько
 * кодов, заметки, категория, оформление и фотографии сторон.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditCardScreen(
    state: EditState,
    storeSuggestions: List<Pair<String, String>>,
    cardArt: ru.bereza.megakart.data.CardArtRepository,
    artworks: List<ru.bereza.megakart.data.CardArt>,
    allArtworks: List<ru.bereza.megakart.data.CardArt>,
    onBack: () -> Unit,
    onOpenCatalog: () -> Unit,
    onStoreNameChange: (String) -> Unit,
    onPickStoreSuggestion: (String) -> Unit,
    onArtworkChange: (String?) -> Unit,
    onRemoveArtwork: (String) -> Unit = {},
    onUseSavedCustomArt: () -> Unit = {},
    onPickArtwork: (String) -> Unit = {},
    onCustomArt: (Uri) -> Unit,
    onCustomArtBitmap: (android.graphics.Bitmap) -> Unit,
    onClearCustomArt: () -> Unit,
    onSuggestArtwork: () -> Unit,
    onTitleChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPaletteChange: (String) -> Unit,
    onFavoriteChange: (Boolean) -> Unit,
    onGiftCardChange: (Boolean) -> Unit,
    onBalanceChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onExpiryChange: (Long?) -> Unit,
    onUpdateCode: (String, String, String) -> Unit,
    onRemoveCode: (String) -> Unit,
    onSetPrimary: (String) -> Unit,
    onAddCode: (String, String) -> Unit,
    onFrontImage: (Uri) -> Unit,
    onBackImage: (Uri) -> Unit,
    onClearFront: () -> Unit,
    onClearBack: () -> Unit,
    savedLocations: List<ru.bereza.megakart.data.SavedPoint>,
    onAddLocation: () -> Unit,
    onAddPoint: (ru.bereza.megakart.util.GeoPoint) -> Unit,
    onShowMessage: (String) -> Unit,
    onRemoveLocation: (String) -> Unit,
    onRemovePendingPoint: (Int) -> Unit,
    onGeoDenied: () -> Unit,
    onSave: () -> Unit,
    onMessageShown: () -> Unit
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showExpiryDialog by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var showAllArt by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var pasteBusy by remember { mutableStateOf(false) }
    val pasteScope = rememberCoroutineScope()

    fun hasGeoPermission(): Boolean = androidx.core.content.ContextCompat.checkSelfPermission(
        context,
        android.Manifest.permission.ACCESS_FINE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    val geoPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onAddLocation() else onGeoDenied() }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val value = result.data?.getStringExtra(ScannerActivity.EXTRA_VALUE)
            val format = result.data?.getStringExtra(ScannerActivity.EXTRA_FORMAT)
            if (!value.isNullOrBlank()) {
                onAddCode(format ?: "CODE_128", value)
            }
        }
    }

    // Выбрали фото — сразу предлагаем кадрирование.
    var pendingCrop by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val screenContext = androidx.compose.ui.platform.LocalContext.current
    val artLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCrop = runCatching {
                screenContext.contentResolver.openInputStream(uri)?.use { input ->
                    android.graphics.BitmapFactory.decodeStream(input)
                }
            }.getOrNull()
        }
    }

    val frontLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onFrontImage) }
    val backLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onBackImage) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageShown()
        }
    }

    // Диалог кадрирования выбранного фото.
    val cropSource = pendingCrop
    if (cropSource != null) {
        CropEditorDialog(
            source = cropSource,
            onApply = { bitmap ->
                pendingCrop = null
                onCustomArtBitmap(bitmap)
            },
            onDismiss = { pendingCrop = null }
        )
    }

    var removeTarget by remember { mutableStateOf<String?>(null) }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.cardId == null) "Новая карта" else "Изменить карту",
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (state.storeName.isNotBlank() || state.codes.any { it.rawValue.isNotBlank() }) {
                            confirmDiscard = true
                        } else onBack()
                    }) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад") }
                },
                actions = {
                    TextButton(
                        onClick = onSave,
                        enabled = state.canSave
                    ) {
                        Text("Сохранить", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp)
        ) {
            item {
                // Магазин.
                SectionHeader("Магазин", modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                OutlinedTextField(
                    value = state.storeName,
                    onValueChange = onStoreNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название магазина") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        IconButton(onClick = onOpenCatalog) {
                            Icon(Icons.Rounded.Storefront, contentDescription = "Каталог")
                        }
                    }
                )
                if (state.storeName.isBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        storeSuggestions.take(4).forEach { (id, name) ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                onClick = { onPickStoreSuggestion(id) }
                            ) {
                                Text(
                                    name,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.title,
                    onValueChange = onTitleChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название карты (необязательно)") },
                    placeholder = { Text("Например: Бонусная карта") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            item {
                Spacer(Modifier.height(16.dp))
                SectionHeader("Коды карты")
                Spacer(Modifier.height(4.dp))
                if (state.codes.size > 1) {
                    Text(
                        "Основной код показывается на экране карты. Значения не изменяются при сохранении.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.codes.forEach { code ->
                    CodeEditor(
                        code = code,
                        isPrimary = code.isPrimary,
                        showPrimaryPicker = state.codes.size > 1,
                        onUpdate = { format, value -> onUpdateCode(code.id, format, value) },
                        onRemove = { onRemoveCode(code.id) },
                        onSetPrimary = { onSetPrimary(code.id) }
                    )
                }
                if (state.duplicateStore != null) {
                    Text(
                        "Похожая карта уже есть: ${state.duplicateStore}. Сохранить всё равно можно.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scanLauncher.launch(android.content.Intent(context, ScannerActivity::class.java))
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Сканировать", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { onAddCode("CODE_128", "") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ещё код", fontSize = 13.sp)
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader("Категория")
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    defaultCategories.forEach { category ->
                        val selected = state.categoryId == category.id
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface,
                            onClick = { onCategoryChange(category.id) }
                        ) {
                            Text(
                                "${category.emoji} ${category.title}",
                                fontSize = 12.sp,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader(
                    "Оформление карты",
                    action = {
                        TextButton(onClick = { showAllArt = true }) {
                            Text("Все макеты", fontSize = 12.sp)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))

                // Предпросмотр выбранного макета.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.58f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(
                                    paletteStart(state.paletteId),
                                    paletteEnd(state.paletteId)
                                )
                            )
                        )
                ) {
                    val customFile = ru.bereza.megakart.util.AppFiles.resolve(
                        androidx.compose.ui.platform.LocalContext.current,
                        state.customArt
                    )
                    when {
                        state.customArtBitmap != null -> Image(
                            bitmap = state.customArtBitmap.asImageBitmap(),
                            contentDescription = "Свой макет",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        state.newArtworkUri != null -> UriImage(
                            uri = state.newArtworkUri,
                            modifier = Modifier.fillMaxSize()
                        )
                        customFile != null -> ru.bereza.megakart.ui.components.LocalImage(
                            file = customFile,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        state.artworkAsset != null -> ArtworkImage(
                            repository = cardArt,
                            assetPath = state.artworkAsset,
                            modifier = Modifier.fillMaxSize(),
                            scrim = false
                        )
                        else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                state.storeName.ifBlank { "Ваша карта" },
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                state.codes.firstOrNull()?.rawValue?.let { Format.groupNumber(it) }.orEmpty(),
                                color = Color.White.copy(alpha = 0.9f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                        }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                if (artworks.isNotEmpty()) {
                    Text(
                        "Макеты для «${state.storeName}»",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        contentPadding = PaddingValues(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            // Есть сохранённое фото и макет выбран — клик вернёт фото
                            // основным вариантом. Нет фото — открывается галерея.
                            ArtworkChoice(
                                selected = state.customArt != null &&
                                    state.artworkAsset == null &&
                                    state.newArtworkUri == null &&
                                    state.customArtBitmap == null,
                                label = "Своё фото",
                                onClick = {
                                    if (state.customArt != null &&
                                        state.artworkAsset != null
                                    ) {
                                        onUseSavedCustomArt()
                                    } else {
                                        artLauncher.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    }
                                }
                            ) { CustomArtThumb() }
                        }
                        item {
                            ArtworkChoice(
                                selected = state.artworkAsset == null &&
                                    state.newArtworkUri == null,
                                label = "Убрать макет",
                                onClick = {
                                    onClearCustomArt()
                                    onArtworkChange(null)
                                }
                            ) { NoArtworkThumb() }
                        }
                        val combined = buildList {
                            addAll(artworks)
                            // Выбранные из библиотеки тоже показываем вариантами.
                            state.pickedArtworks.forEach { path ->
                                allArtworks.firstOrNull { it.assetPath == path }?.let { add(it) }
                            }
                        }
                        // Не больше трёх вариантов: текущий и два запасных.
                        val visibleArtworks = combined
                            .distinctBy { it.assetPath }
                            .filter { it.assetPath !in state.removedArtwork }
                            .let { list ->
                                val current = list.firstOrNull {
                                    it.assetPath == state.artworkAsset
                                }
                                val rest = list.filter {
                                    it.assetPath != state.artworkAsset
                                }.take(2)
                                (listOfNotNull(current) + rest)
                                    .distinctBy { it.assetPath }
                                    .take(3)
                            }
                        // Нумерация по порядку: текущий — «Вариант 1»,
                        // остальные — 2 и 3. При удалении номера сдвигаются.
                        itemsIndexed(visibleArtworks, key = { _, art -> art.assetPath }) { index, art ->
                            ArtworkChoice(
                                selected = index == 0,
                                label = "Вариант ${index + 1}",
                                onClick = { onArtworkChange(art.assetPath) },
                                onLongClick = { removeTarget = art.assetPath }
                            ) {
                                ArtworkThumb(cardArt, art.assetPath)
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Фирменный макет не найден — можно выбрать из библиотеки.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onSuggestArtwork) { Text("Подобрать", fontSize = 12.sp) }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Цвет карты, если макет не выбран",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val argb = ru.bereza.megakart.util.CoverPalette.dominantColor(
                                context,
                                state.artworkAsset,
                                state.customArt ?: state.frontPath
                            )
                            if (argb != null) {
                                onPaletteChange(
                                    ru.bereza.megakart.util.CoverPalette.nearestPalette(argb)
                                )
                            }
                        }
                    ) { Text("Цвет из макета", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    cardPalettes.forEach { palette ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(palette.start, palette.end)
                                    )
                                )
                                .then(
                                    if (state.paletteId == palette.id) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    } else Modifier
                                )
                                .clickable { onPaletteChange(palette.id) }
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader("Заметки")
                Spacer(Modifier.height(6.dp))
                LaunchedEffect(Unit) { delay(350) }
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotesChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    placeholder = { Text("ПИН-код, условия, срок действия…") },
                    shape = RoundedCornerShape(14.dp)
                )
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader("Фотографии")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Фото самой карты: лицевая и обратная сторона. Лицевая используется " +
                        "как обложка, если для магазина нет фирменного макета.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PhotoSlot(
                        title = "Фото 1",
                        path = state.frontPath,
                        newUri = state.newFrontUri,
                        modifier = Modifier.weight(1f),
                        onPick = {
                            frontLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClear = onClearFront
                    )
                    PhotoSlot(
                        title = "Фото 2",
                        path = state.backPath,
                        newUri = state.newBackUri,
                        modifier = Modifier.weight(1f),
                        onPick = {
                            backLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClear = onClearBack
                    )
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader("Геопозиция магазина")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Точка хранится только на устройстве. Приложение проверяет её " +
                        "только при открытии — GPS не работает в фоне.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (hasGeoPermission()) onAddLocation()
                        else geoPermissionLauncher.launch(
                            android.Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Определить здесь (по GPS)", fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Магазин в другом месте? Найдите его в картах и поделитесь местом в «СкидКа» " +
                        "или вставьте ссылку. Точек может быть несколько — например, все ваши «Магниты».",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val totalPoints = savedLocations.size + state.pendingPoints.size
                if (totalPoints > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Точек: $totalPoints из 10 · карта поднимется рядом с любой из них",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val query = state.storeName.ifBlank { "магазин" }
                    OutlinedButton(
                        onClick = {
                            if (!ru.bereza.megakart.util.Places.openYandexMaps(context, query)) {
                                onShowMessage("Яндекс.Карты не найдены на устройстве")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Яндекс", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            if (!ru.bereza.megakart.util.Places.open2Gis(context, query)) {
                                onShowMessage("2ГИС не найден на устройстве")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("2ГИС", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            if (!ru.bereza.megakart.util.Places.openGoogleMaps(context, query)) {
                                onShowMessage("Карты не найдены на устройстве")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Google", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        pasteText = ""
                        showPasteDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Вставить ссылку или координаты", fontSize = 12.sp)
                }
                // Точки новой карты: запишутся в базу вместе с картой.
                state.pendingPoints.forEachIndexed { index, pending ->
                    GeoPointRow(
                        title = pending.label ?: state.storeName.ifBlank { "Точка магазина" },
                        subtitle = "будет сохранена вместе с картой",
                        onDelete = { onRemovePendingPoint(index) }
                    )
                }
                savedLocations.forEach { location ->
                    GeoPointRow(
                        title = location.label ?: state.storeName.ifBlank { "Точка магазина" },
                        subtitle = "радиус ${location.radiusMeters} м · ${Format.date(location.createdAt)}",
                        onDelete = { onRemoveLocation(location.id) }
                    )
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("В избранное", modifier = Modifier.weight(1f))
                    Switch(checked = state.favorite, onCheckedChange = onFavoriteChange)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Подарочная карта")
                        Text(
                            "Баланс и срок действия",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.giftCard, onCheckedChange = onGiftCardChange)
                }
                if (state.giftCard) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = state.balance,
                            onValueChange = onBalanceChange,
                            label = { Text("Баланс") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = state.currency,
                            onValueChange = onCurrencyChange,
                            label = { Text("Валюта") },
                            modifier = Modifier.width(110.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable { showExpiryDialog = true }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Действует до", modifier = Modifier.weight(1f))
                            Text(
                                state.expiresAt?.let { Format.date(it) } ?: "не указан",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = state.canSave,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (state.cardId == null) "Добавить карту" else "Сохранить изменения")
                }
                if (state.codeWarning != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        state.codeWarning!!,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Ссылка или координаты") },
            text = {
                Column {
                    Text(
                        "В Яндекс.Картах или 2ГИС нажмите «Поделиться» → «Скопировать ссылку» " +
                            "и вставьте её сюда. Можно вставить и координаты вида 55.7558, 37.6173.",
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        label = { Text("Ссылка или координаты") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pasteBusy = true
                    pasteScope.launch {
                        val point = ru.bereza.megakart.util.Places.parseCoordinates(pasteText)
                            ?: ru.bereza.megakart.util.Places.resolveCoordinates(pasteText)
                        pasteBusy = false
                        if (point != null) {
                            onAddPoint(point)
                            showPasteDialog = false
                        } else {
                            onShowMessage(
                                "Не удалось найти координаты. Откройте точку в картах, " +
                                    "нажмите «Поделиться» и выберите «СкидКа»"
                            )
                        }
                    }
                }) { Text(if (pasteBusy) "Ищу…" else "Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showExpiryDialog) {
        val calendar = Calendar.getInstance()
        state.expiresAt?.let { calendar.timeInMillis = it }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val selected = Calendar.getInstance().apply {
                    set(year, month, day, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onExpiryChange(selected.timeInMillis)
                showExpiryDialog = false
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).apply {
            setOnCancelListener { showExpiryDialog = false }
        }.show()
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Закрыть без сохранения?") },
            text = { Text("Введённые данные не будут сохранены.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onBack()
                }) { Text("Закрыть") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Продолжить") }
            }
        )
    }

    if (showAllArt) {
        var artQuery by remember { mutableStateOf("") }
        val filtered = remember(artQuery, allArtworks) {
            if (artQuery.isBlank()) allArtworks
            else allArtworks.filter {
                it.storeName.contains(artQuery, ignoreCase = true) ||
                    it.key.contains(artQuery.lowercase().replace(" ", ""))
            }
        }
        Dialog(
            onDismissRequest = { showAllArt = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.96f)
                    .fillMaxHeight(0.92f),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Библиотека макетов",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showAllArt = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = artQuery,
                        onValueChange = { artQuery = it },
                        placeholder = { Text("Название магазина", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onArtworkChange(null)
                                showAllArt = false
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Без макета (цвет карты)", fontSize = 13.sp)
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(filtered.distinctBy { it.assetPath }, key = { it.assetPath }) { art ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPickArtwork(art.assetPath)
                                        showAllArt = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    ArtworkImage(
                                        repository = cardArt,
                                        assetPath = art.assetPath,
                                        modifier = Modifier.fillMaxSize(),
                                        scrim = false
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        art.storeName,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "вариант ${art.variant}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (state.artworkAsset == art.assetPath) {
                                    Text("✓", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Удалить макет?") },
            text = {
                Text(
                    "Макет уберётся из оформления этой карты. Карта станет цветной " +
                        "или покажет своё фото. Вернуть можно через «Все макеты»."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeTarget = null
                        onRemoveArtwork(target)
                    }
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text("Отмена") }
            }
        )
    }

}

@Composable
private fun GeoPointRow(title: String, subtitle: String, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = "Удалить точку",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun ArtworkThumb(repository: ru.bereza.megakart.data.CardArtRepository, assetPath: String) {
    Box(
        modifier = Modifier
            .size(width = 92.dp, height = 58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        ArtworkImage(
            repository = repository,
            assetPath = assetPath,
            modifier = Modifier.fillMaxSize(),
            scrim = false
        )
    }
}

@Composable
internal fun NoArtworkThumb() {
    Box(
        modifier = Modifier
            .size(width = 92.dp, height = 58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text("цвет", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ArtworkChoice(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val pressed = androidx.compose.foundation.interaction.MutableInteractionSource()
    Column(
        modifier = Modifier
            .combinedClickable(
                interactionSource = pressed,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .then(
                if (selected) Modifier
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                else Modifier
            )
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
        Text(
            label,
            fontSize = 10.sp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

private fun paletteStart(id: String): Color =
    ru.bereza.megakart.ui.theme.paletteFor(id).start

private fun paletteEnd(id: String): Color =
    ru.bereza.megakart.ui.theme.paletteFor(id).end

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CodeEditor(
    code: CodeDraft,
    isPrimary: Boolean,
    showPrimaryPicker: Boolean,
    onUpdate: (String, String) -> Unit,
    onRemove: () -> Unit,
    onSetPrimary: () -> Unit
) {
    var formatMenu by remember { mutableStateOf(false) }
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = 6
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        onClick = { formatMenu = true }
                    ) {
                        Text(
                            BarcodeFormats.title(code.format),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    DropdownMenu(expanded = formatMenu, onDismissRequest = { formatMenu = false }) {
                        BarcodeFormats.all.forEach { info ->
                            DropdownMenuItem(
                                text = { Text("${info.title} · ${info.id}") },
                                onClick = {
                                    formatMenu = false
                                    onUpdate(info.id, code.rawValue)
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (isPrimary) {
                    Text(
                        "основной",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (showPrimaryPicker) {
                    TextButton(onClick = onSetPrimary) {
                        Text("сделать основным", fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Удалить код",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            OutlinedTextField(
                value = code.rawValue,
                onValueChange = { onUpdate(code.format, it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Номер или содержимое кода") },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(12.dp)
            )
            val warning = BarcodeFormats.validate(code.format, code.rawValue)
            if (warning != null && code.rawValue.isNotBlank()) {
                Text(
                    warning,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun PhotoSlot(
    title: String,
    path: String?,
    newUri: Uri?,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(path) { path?.let { File(context.filesDir, it) } }
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.58f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            when {
                newUri != null -> UriImage(
                    uri = newUri,
                    modifier = Modifier.fillMaxSize()
                )
                file != null -> LocalImage(
                    file = file,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                else -> Box(
                    modifier = Modifier.fillMaxSize().clickable(onClick = onPick),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Добавить", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (newUri != null || file != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Удалить фото",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Text(
            title,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** Миниатюра пункта «Своё фото»: рамка с плюсом и подсказкой. */
@Composable
private fun CustomArtThumb() {
    Box(
        modifier = Modifier
            .size(width = 104.dp, height = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                "Галерея",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
