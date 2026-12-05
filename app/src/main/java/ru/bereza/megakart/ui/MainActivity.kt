package ru.bereza.megakart.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlin.math.abs
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.BuildConfig
import ru.bereza.megakart.MegaKartApp
import ru.bereza.megakart.R
import ru.bereza.megakart.backup.RestoreMode
import ru.bereza.megakart.data.AppSettings
import ru.bereza.megakart.data.ThemeMode
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.ui.barcode.FullscreenBarcodeActivity
import ru.bereza.megakart.ui.components.AddCardOptions
import ru.bereza.megakart.ui.components.BottomTab
import ru.bereza.megakart.ui.components.GlassBottomBar
import ru.bereza.megakart.ui.scan.CodeScanner
import ru.bereza.megakart.ui.scan.ScannerActivity
import ru.bereza.megakart.ui.screens.AboutScreen
import ru.bereza.megakart.ui.screens.BackupScreen
import ru.bereza.megakart.ui.screens.CardDetailScreen
import ru.bereza.megakart.ui.screens.CategoriesScreen
import ru.bereza.megakart.ui.screens.DonateScreen
import ru.bereza.megakart.ui.screens.EditCardScreen
import ru.bereza.megakart.ui.screens.ImportScreen
import ru.bereza.megakart.ui.screens.MainScreen
import ru.bereza.megakart.ui.screens.SettingsScreen
import ru.bereza.megakart.ui.screens.StorePickerScreen
import ru.bereza.megakart.ui.theme.MegaKartTheme
import ru.bereza.megakart.ui.vm.BackupViewModel
import ru.bereza.megakart.ui.vm.CardDetailViewModel
import ru.bereza.megakart.ui.vm.EditCardViewModel
import ru.bereza.megakart.ui.vm.ImportViewModel
import ru.bereza.megakart.ui.vm.MainViewModel
import ru.bereza.megakart.ui.vm.StorePickerViewModel
import ru.bereza.megakart.util.GeoPoint
import ru.bereza.megakart.util.Places

/**
 * Единственная Activity приложения: экраны переключаются навигацией Compose,
 * нижняя стеклянная панель общая для основных разделов.
 */
class MainActivity : ComponentActivity() {

    /** Точка, которой с пользователем поделились Яндекс.Карты или 2ГИС. */
    private val sharedPoint = mutableStateOf<GeoPoint?>(null)

    /** Виджет попросил открыть добавление карты (ячейка «+»). */
    private val widgetAdd = mutableStateOf(false)

    /** Виджет попросил открыть конкретную карту. */
    private val widgetCard = mutableStateOf<String?>(null)

    /**
     * true, если система восстанавливает приложение после того, как его
     * выгрузили из памяти. В этом случае всегда открываем список карт,
     * а не последний экран (иначе приложение «застревает» на «О приложении»).
     */
    private var restoredFromDeath = false

    override fun onCreate(savedInstanceState: Bundle?) {
        restoredFromDeath = savedInstanceState != null && !isChangingConfigurations
        super.onCreate(savedInstanceState)
        runCatching { applySavedIcon() }
        runCatching {
            updates = ru.bereza.megakart.util.RuStoreUpdates(this)
                .also { it.checkOnLaunch() }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        runCatching { handleSharedIntent(intent) }
        runCatching { handleWidgetIntent(intent) }
        setContent {
            val container = (application as MegaKartApp).container
            val settings by container.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MegaKartTheme(darkTheme = dark) {
                // Фон под переходами: при сдвиге экранов не должно быть белой полосы.
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    MegaKartNavHost(
                        container = container,
                        settings = settings,
                        sharedPoint = sharedPoint.value,
                        openAddOnStart = widgetAdd.value,
                        onAddOpened = { widgetAdd.value = false },
                        openCardOnStart = widgetCard.value,
                        onCardOpened = { widgetCard.value = null },
                        onSharedPointHandled = { sharedPoint.value = null }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Данные могли измениться — обновляем карточки в виджете.
        runCatching { ru.bereza.megakart.widget.CardWidgetProvider.refreshAll(this) }
        applyNfcPause()
        updates?.onResume()
    }

    override fun onPause() {
        super.onPause()
        ru.bereza.megakart.util.NfcPauseManager.disable(this)
    }

    /** Ставит NFC на паузу, если пользователь включил это в настройках. */
    private fun applyNfcPause() {
        val container = (application as MegaKartApp).container
        ru.bereza.megakart.util.NfcPauseManager.apply(
            this,
            container.settingsRepository.cached.nfcPause
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { handleSharedIntent(intent) }
        runCatching { handleWidgetIntent(intent) }
        // Возврат из приложения оплаты RuStore Pay.
        runCatching { (application as MegaKartApp).container.ruStoreBilling.onNewIntent(intent) }
    }

    private var updates: ru.bereza.megakart.util.RuStoreUpdates? = null

    /** Ставит сохранённую иконку; если её больше нет — «карты». */
    private fun applySavedIcon() {
        val container = (application as MegaKartApp).container
        lifecycleScope.launch {
            val variant = runCatching { container.settingsRepository.settings.first().iconVariant }
                .getOrDefault("cards")
            ru.bereza.megakart.util.IconSwitcher.apply(this@MainActivity, variant)
        }
    }

    /** Тап по карте в виджете: открываем экран этой карты. */
    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(
                ru.bereza.megakart.widget.CardWidgetProvider.EXTRA_OPEN_ADD,
                false
            ) == true
        ) {
            widgetAdd.value = true
        }
        val cardId = intent?.getStringExtra(
            ru.bereza.megakart.widget.CardWidgetProvider.EXTRA_CARD_ID
        ) ?: return
        widgetCard.value = cardId
    }

    private fun handleSharedIntent(intent: Intent?) {
        if (intent == null) return
        val text = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
        if (text.isNullOrBlank()) return
        // Короткие ссылки (yandex.ru/maps/-/…, maps.app.goo.gl/…) приходится
        // разворачивать по сети, поэтому разбор идёт в корутине.
        lifecycleScope.launch {
            val parsed = Places.resolveCoordinates(text)
            parsed?.let { sharedPoint.value = it }
        }
    }
}

private fun <T : ViewModel> factoryOf(create: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MegaKartNavHost(
    container: AppContainer,
    settings: AppSettings,
    sharedPoint: GeoPoint? = null,
    onSharedPointHandled: () -> Unit = {},
    openAddOnStart: Boolean = false,
    onAddOpened: () -> Unit = {},
    openCardOnStart: String? = null,
    onCardOpened: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cards by container.cardRepository.cards.collectAsStateWithLifecycle(initialValue = emptyList())
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    // Виджет может попросить сразу открыть добавление карты.
    LaunchedEffect(openAddOnStart) {
        if (openAddOnStart) {
            showAddSheet = true
            onAddOpened()
        }
    }

    // Тап по карте в виджете открывает экран этой карты.
    LaunchedEffect(openCardOnStart) {
        val id = openCardOnStart
        if (id != null) {
            // popUpTo("main"): каждый тап с виджета не должен накапливать
            // экраны карт в стеке — иначе «Назад» листает карты, а не выходит
            // на главную.
            navController.navigate("card/$id") {
                popUpTo("main") { inclusive = false }
                launchSingleTop = true
            }
            onCardOpened()
        }
    }

    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route

    val goTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo("main") { inclusive = false }
            launchSingleTop = true
        }
    }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val value = result.data?.getStringExtra(ScannerActivity.EXTRA_VALUE)
            val format = result.data?.getStringExtra(ScannerActivity.EXTRA_FORMAT)
            if (!value.isNullOrBlank()) {
                navController.navigate("edit?value=${Uri.encode(value)}&format=${Uri.encode(format ?: "CODE_128")}")
            }
        }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val codes = CodeScanner.scanImage(context, uri)
                if (codes.isNotEmpty()) {
                    val code = codes.first()
                    navController.navigate(
                        "edit?value=${Uri.encode(code.value)}&format=${Uri.encode(code.formatId)}"
                    )
                } else {
                    android.widget.Toast.makeText(
                        context,
                        "На фотографии не найден код. Введите номер вручную.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = "main",
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(currentRoute) {
                val tabs = listOf("main", "categories", "backup", "settings")
                if (currentRoute !in tabs) return@pointerInput
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = {
                        val threshold = size.width * 0.22f
                        val index = tabs.indexOf(currentRoute)
                        when {
                            dragged < -threshold && index < tabs.lastIndex ->
                                goTab(tabs[index + 1])
                            dragged > threshold && index > 0 ->
                                goTab(tabs[index - 1])
                        }
                        dragged = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        dragged += amount
                        if (abs(dragged) > 24f) change.consume()
                    }
                )
            },
        // Переходы как в Telegram Desktop: новый экран въезжает справа с лёгким
        // затемнением старого, назад — уезжает вправо. Без резких вспышек:
        // фон под переходами совпадает с фоном приложения.
        enterTransition = {
            val dir = tabDirection(initialState.destination.route, targetState.destination.route)
            if (dir != 0) {
                // Переключение вкладок: новая выезжает сбоку, как в Telegram.
                slideInHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    initialOffsetX = { full -> dir * full / 3 }
                ) + fadeIn(animationSpec = tween(200))
            } else {
                slideInHorizontally(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    initialOffsetX = { full -> full / 3 }
                ) + fadeIn(animationSpec = tween(220))
            }
        },
        exitTransition = {
            val dir = tabDirection(initialState.destination.route, targetState.destination.route)
            if (dir != 0) {
                slideOutHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetX = { full -> -dir * full / 6 }
                ) + fadeOut(animationSpec = tween(200))
            } else {
                slideOutHorizontally(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    targetOffsetX = { full -> -full / 6 }
                ) + fadeOut(animationSpec = tween(260))
            }
        },
        popEnterTransition = {
            val dir = tabDirection(initialState.destination.route, targetState.destination.route)
            if (dir != 0) {
                slideInHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    initialOffsetX = { full -> -dir * full / 6 }
                ) + fadeIn(animationSpec = tween(200))
            } else {
                slideInHorizontally(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    initialOffsetX = { full -> -full / 6 }
                ) + fadeIn(animationSpec = tween(200))
            }
        },
        popExitTransition = {
            val dir = tabDirection(initialState.destination.route, targetState.destination.route)
            if (dir != 0) {
                slideOutHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetX = { full -> dir * full / 3 }
                ) + fadeOut(animationSpec = tween(200))
            } else {
                slideOutHorizontally(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    targetOffsetX = { full -> full / 3 }
                ) + fadeOut(animationSpec = tween(240))
            }
        }
    ) {
        composable(
        "main",
) {
            val viewModel: MainViewModel = viewModel(factory = remember { factoryOf { MainViewModel(container) } })
            val state by viewModel.state.collectAsStateWithLifecycle()
            // Точечная проверка геопозиции при каждом возврате на экран.
            LifecycleResumeEffect(Unit) {
                viewModel.refreshLocation()
                onPauseOrDispose { }
            }
            MainScreen(
                state = state,
                cardArt = container.cardArtRepository,
                onQueryChange = viewModel::setQuery,
                onCategoryChange = viewModel::setCategory,
                onOpenCard = { id -> navController.navigate("card/$id") },
                onQuickShow = { cardId ->
                    // Долгое нажатие на плитке: сразу полноэкранный код карты.
                    val target = cards.firstOrNull { it.card.id == cardId }
                    val code = target?.barcodes?.firstOrNull { it.isPrimary }
                        ?: target?.barcodes?.firstOrNull()
                    if (target != null && code != null) {
                        context.startActivity(
                            Intent(context, FullscreenBarcodeActivity::class.java).apply {
                                putExtra(
                                    FullscreenBarcodeActivity.EXTRA_TITLE,
                                    target.card.storeName
                                )
                                putExtra(FullscreenBarcodeActivity.EXTRA_VALUE, code.rawValue)
                                putExtra(FullscreenBarcodeActivity.EXTRA_FORMAT, code.format)
                                putExtra(
                                    FullscreenBarcodeActivity.EXTRA_SHOW_NUMBER,
                                    settings.showNumberOnBarcode
                                )
                            }
                        )
                    }
                },
                onEditCard = { id -> navController.navigate("edit?cardId=$id") },
                onDeleteCard = { id -> viewModel.delete(id) },
                onToggleFavorite = { card -> viewModel.toggleFavorite(card) },
                onShareCard = { card -> shareCard(context, card) },
                onSetViewMode = viewModel::setViewMode,
                onSetSortMode = viewModel::setSortMode,
                onOpenCategories = { goTab("categories") },
                onOpenBackup = { goTab("backup") },
                onOpenSettings = { goTab("settings") },
                onExportArchive = { uri ->
                    scope.launch {
                        runCatching { container.backupManager.exportTo(uri) }
                    }
                },
                onOpenImport = { navController.navigate("import") },
                onShareCards = { cards -> shareCards(context, cards) },
                onMoveCard = viewModel::moveCard,
                onAdd = { showAddSheet = true }
            )
        }

        composable(
        "categories",
) {
            CategoriesScreen(
                cards = cards,
                onOpenAll = {
                    container.filterRequest.value = ""
                    goTab("main")
                },
                onOpenCategory = { id ->
                    container.filterRequest.value = id
                    goTab("main")
                },
                onOpenFavorites = {
                    container.filterRequest.value = ru.bereza.megakart.ui.vm.FAVORITES_FILTER
                    goTab("main")
                },
                onOpenCards = { goTab("main") },
                onOpenBackup = { goTab("backup") },
                onOpenSettings = { goTab("settings") },
                onAdd = { showAddSheet = true }
            )
        }

        composable("card/{cardId}") { entry ->
            val cardId = entry.arguments?.getString("cardId").orEmpty()
            val viewModel: CardDetailViewModel = viewModel(
                factory = remember(cardId) { factoryOf { CardDetailViewModel(container, cardId) } }
            )
            val card by viewModel.card.collectAsStateWithLifecycle()
            CardDetailScreen(
                card = card,
                cardArt = container.cardArtRepository,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate("edit?cardId=$id") },
                onCustomArt = { id -> navController.navigate("cropCover/$id") },
                onDelete = { viewModel.delete { navController.popBackStack() } },
                onShare = { item -> shareCard(context, item) },
                onToggleFavorite = { current -> viewModel.toggleFavorite(current) },
                onSetPrimary = viewModel::setPrimaryBarcode,
                onChangeArtwork = { assetPath ->
                    val id = card?.card?.id
                    if (id != null) {
                        scope.launch { container.cardRepository.setArtwork(id, assetPath) }
                    }
                },
                onShowFullscreen = { barcode ->
                    context.startActivity(
                        Intent(context, FullscreenBarcodeActivity::class.java).apply {
                            putExtra(
                                FullscreenBarcodeActivity.EXTRA_TITLE,
                                card?.card?.storeName.orEmpty()
                            )
                            putExtra(FullscreenBarcodeActivity.EXTRA_VALUE, barcode.rawValue)
                            putExtra(FullscreenBarcodeActivity.EXTRA_FORMAT, barcode.format)
                            putExtra(
                                FullscreenBarcodeActivity.EXTRA_SHOW_NUMBER,
                                settings.showNumberOnBarcode
                            )
                        }
                    )
                }
            )
        }


        composable("cropCover/{cardId}") { entry ->
            val cardId = entry.arguments?.getString("cardId").orEmpty()
            val context = LocalContext.current
            val source by produceState<android.graphics.Bitmap?>(initialValue = null, cardId) {
                value = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val card = container.cardRepository.getCard(cardId)
                        // Берём текущий макет, иначе фото карты.
                        val path = card?.card?.customArt ?: card?.frontImage?.path
                        val file = ru.bereza.megakart.util.AppFiles.resolve(context, path)
                        file?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
                    }.getOrNull()
                }
            }
            ru.bereza.megakart.ui.screens.CoverCropScreen(
                initialImage = source,
                onBack = { navController.popBackStack() },
                onApply = { bitmap ->
                    scope.launch {
                        val bytes = java.io.ByteArrayOutputStream().use { out ->
                            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                            out.toByteArray()
                        }
                        val path = container.imageStore.savePng(bytes, cardId, "art")
                        if (path != null) {
                            container.cardRepository.setCustomArt(cardId, path)
                            ru.bereza.megakart.widget.CardWidgetProvider.refreshAll(context)
                        }
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(
            route = "edit?cardId={cardId}&storeId={storeId}&value={value}&format={format}",
            arguments = listOf(
                navArgument("cardId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("storeId") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("value") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("format") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { entry ->
            val cardId = entry.arguments?.getString("cardId")
            val storeId = entry.arguments?.getString("storeId")
            val value = entry.arguments?.getString("value")
            val format = entry.arguments?.getString("format")
            val viewModel: EditCardViewModel = viewModel(
                factory = remember(cardId, storeId, value, format) {
                    factoryOf { EditCardViewModel(container, cardId, storeId, value, format) }
                }
            )
            val state by viewModel.state.collectAsStateWithLifecycle()
            val artworks by viewModel.artworks.collectAsStateWithLifecycle()
            val allArtworks by viewModel.allArtworks.collectAsStateWithLifecycle()
            val savedLocations by viewModel.locations.collectAsStateWithLifecycle()
            val stores by container.catalogRepository.stores.collectAsStateWithLifecycle(initialValue = emptyList())
            val suggestions = remember(stores) {
                stores.filter { it.usageCount > 0 || it.popular }.take(6).map { it.id to it.name }
            }
            val isNew = cardId == null

            EditCardScreen(
                state = state,
                storeSuggestions = suggestions,
                cardArt = container.cardArtRepository,
                artworks = artworks,
                allArtworks = allArtworks,
                onBack = { navController.popBackStack() },
                onOpenCatalog = { navController.navigate("stores?fromCreate=true") },
                onStoreNameChange = viewModel::setStoreName,
                onPickStoreSuggestion = { id -> stores.firstOrNull { it.id == id }?.let(viewModel::applyStore) },
                onArtworkChange = viewModel::setArtwork,
                onRemoveArtwork = viewModel::removeArtwork,
                onPickArtwork = viewModel::pickArtwork,
                onUseSavedCustomArt = viewModel::useSavedCustomArt,
                onCustomArt = viewModel::setCustomArt,
                onCustomArtBitmap = viewModel::setCustomArtBitmap,
                onClearCustomArt = viewModel::clearCustomArt,
                onSuggestArtwork = viewModel::useSuggestedArtwork,
                onTitleChange = viewModel::setTitle,
                onNotesChange = viewModel::setNotes,
                onCategoryChange = viewModel::setCategory,
                onPaletteChange = viewModel::setPalette,
                onFavoriteChange = viewModel::setFavorite,
                onGiftCardChange = viewModel::setGiftCard,
                onBalanceChange = viewModel::setBalance,
                onCurrencyChange = viewModel::setCurrency,
                onExpiryChange = viewModel::setExpiry,
                onUpdateCode = viewModel::updateCode,
                onRemoveCode = viewModel::removeCode,
                onSetPrimary = viewModel::setPrimary,
                onAddCode = { codeFormat, codeValue -> viewModel.addCode(codeFormat, codeValue) },
                onFrontImage = viewModel::setFrontImage,
                onBackImage = viewModel::setBackImage,
                onClearFront = viewModel::clearFrontImage,
                onClearBack = viewModel::clearBackImage,
                savedLocations = savedLocations,
                onAddLocation = viewModel::addCurrentLocation,
                onAddPoint = viewModel::addPoint,
                onShowMessage = viewModel::showMessage,
                onRemoveLocation = viewModel::removeLocation,
                onRemovePendingPoint = viewModel::removePendingPoint,
                onGeoDenied = viewModel::notifyGeoPermissionDenied,
                onSave = {
                    viewModel.save { id ->
                        navController.popBackStack()
                        if (isNew) navController.navigate("card/$id")
                    }
                },
                onMessageShown = viewModel::clearMessage
            )
        }

        composable(
            route = "stores?fromCreate={fromCreate}",
            arguments = listOf(
                navArgument("fromCreate") { type = NavType.BoolType; defaultValue = true }
            )
        ) { entry ->
            val viewModel: StorePickerViewModel =
                viewModel(factory = remember { factoryOf { StorePickerViewModel(container) } })
            val state by viewModel.state.collectAsStateWithLifecycle()
            StorePickerScreen(
                state = state,
                cardArt = container.cardArtRepository,
                onBack = { navController.popBackStack() },
                onQueryChange = viewModel::setQuery,
                onPick = { store ->
                    navController.popBackStack()
                    navController.navigate("edit?storeId=${store.id}")
                },
                onCreateCustom = { name ->
                    viewModel.createCustom(name, "other") { store ->
                        navController.popBackStack()
                        navController.navigate("edit?storeId=${store.id}")
                    }
                }
            )
        }

        composable("import") {
            val viewModel: ImportViewModel =
                viewModel(factory = remember { factoryOf { ImportViewModel(container) } })
            val state by viewModel.state.collectAsStateWithLifecycle()
            ImportScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onPickFile = viewModel::selectFile,
                onPassword = viewModel::submitPassword,
                onToggle = viewModel::toggle,
                onToggleAll = viewModel::toggleAll,
                onImport = viewModel::runImport,
                onReset = viewModel::reset
            )
        }

        composable(
        "settings",
) {
            SettingsScreen(
                settings = settings,
                cardCount = cards.size,
                cloudConnected = container.backupManager.isCloudConnected(),
                onBack = { navController.popBackStack() },
                onThemeMode = { mode -> scope.launch { container.settingsRepository.setThemeMode(mode) } },
                onBoostBrightness = { value ->
                    scope.launch { container.settingsRepository.setBoostBrightness(value) }
                },
                onKeepScreenOn = { value ->
                    scope.launch { container.settingsRepository.setKeepScreenOn(value) }
                },
                onShowNumber = { value -> scope.launch { container.settingsRepository.setShowNumber(value) } },
    onNfcPause = { value ->
        scope.launch { container.settingsRepository.setNfcPause(value) }
        ru.bereza.megakart.util.NfcPauseManager.applyCurrent(value)
    },
                onSearchNotes = { value -> scope.launch { container.settingsRepository.setSearchNotes(value) } },
                onGeoEnabled = { value -> scope.launch { container.settingsRepository.setGeoEnabled(value) } },
                iconVariant = settings.iconVariant,
                onIconChange = { variant ->
                    scope.launch { container.settingsRepository.setIconVariant(variant) }
                    ru.bereza.megakart.util.IconSwitcher.apply(context, variant)
                },
                onOpenBackup = { goTab("backup") },
                onOpenImport = { navController.navigate("import") },
                    onRefreshArtwork = {
                        scope.launch {
                            var updated = 0
                            container.cardRepository.cards.first().forEach { item ->
                                val current = item.card
                                if (current.artworkAsset != null) return@forEach
                                val asset = container.cardArtRepository
                                    .defaultFor(current.storeId, current.storeName)
                                if (asset != null) {
                                    container.cardRepository.setArtwork(current.id, asset)
                                    updated++
                                }
                            }
                            android.widget.Toast.makeText(
                                context,
                                if (updated > 0) "Макеты подобраны: $updated"
                                else "Все карты уже с макетами",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                onOpenAbout = { navController.navigate("about") },
                onOpenDonate = { navController.navigate("donate") },
                onDeleteAll = { scope.launch { container.cardRepository.deleteAll() } },
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        GlassBottomBar(
                            selected = BottomTab.SETTINGS,
                            onSelect = { tab ->
                                when (tab) {
                                    BottomTab.CARDS -> goTab("main")
                                    BottomTab.CATEGORIES -> goTab("categories")
                                    BottomTab.BACKUP -> goTab("backup")
                                    BottomTab.SETTINGS -> Unit
                                }
                            },
                        )
                    }
                }
            )
        }

        composable(
        "backup",
) {
            val viewModel: BackupViewModel =
                viewModel(factory = remember { factoryOf { BackupViewModel(container) } })
            val state by viewModel.state.collectAsStateWithLifecycle()
            BackupScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onRefresh = viewModel::refresh,
                onConnectToken = viewModel::connectWithToken,
                onConnectCode = viewModel::connectWithCode,
                onDisconnect = viewModel::disconnect,
                onBackupNow = viewModel::backupNow,
                onRestore = { version, code, mode -> viewModel.restore(version, code, mode) },
                onDeleteVersion = viewModel::deleteVersion,
                onDeleteAll = viewModel::deleteAllCloud,
                onAutoBackup = viewModel::setAutoBackup,
                onExportFile = viewModel::exportToFile,
                onImportFile = { uri, code, mode -> viewModel.importFromFile(uri, code, mode) },
                onClearMessages = viewModel::clearMessage,
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        GlassBottomBar(
                            selected = BottomTab.BACKUP,
                            onSelect = { tab ->
                                when (tab) {
                                    BottomTab.CARDS -> goTab("main")
                                    BottomTab.CATEGORIES -> goTab("categories")
                                    BottomTab.BACKUP -> Unit
                                    BottomTab.SETTINGS -> goTab("settings")
                                }
                            },
                        )
                    }
                }
            )
        }

        composable("about") {
            AboutScreen(
                icon = painterResource(R.drawable.app_logo),
                versionName = BuildConfig.VERSION_NAME,
                cardCount = cards.size,
                onBack = { navController.popBackStack() }
            )
        }

        composable("donate") {
            DonateScreen(onBack = { navController.popBackStack() })
        }

        composable("screenshots") {
            val importViewModel: ru.bereza.megakart.ui.vm.ScreenshotImportViewModel =
                viewModel(factory = remember { factoryOf { ru.bereza.megakart.ui.vm.ScreenshotImportViewModel(container) } })
            ru.bereza.megakart.ui.screens.ScreenshotImportScreen(
                viewModel = importViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AddCardOptions(
                onScan = {
                    showAddSheet = false
                    scanLauncher.launch(Intent(context, ScannerActivity::class.java))
                },
                onManual = {
                    showAddSheet = false
                    navController.navigate("edit")
                },
                onCatalog = {
                    showAddSheet = false
                    navController.navigate("stores?fromCreate=true")
                },
                onPhoto = {
                    showAddSheet = false
                    photoLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                onImport = {
                    showAddSheet = false
                    navController.navigate("import")
                },
                onScreenshots = {
                    showAddSheet = false
                    navController.navigate("screenshots")
                }
            )
        }
    }

    if (sharedPoint != null) {
        if (cards.isEmpty()) {
            // Список карт грузится из базы асинхронно: сразу после «Поделиться»
            // он ещё пуст. Ждём загрузку, иначе точка терялась.
            LaunchedEffect(sharedPoint) {
                kotlinx.coroutines.delay(2500)
                if (cards.isEmpty()) {
                    android.widget.Toast.makeText(
                        context,
                        "Сначала добавьте карту, затем привяжите точку",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    onSharedPointHandled()
                }
            }
        } else {
            SharedPointDialog(
                point = sharedPoint,
                cards = cards,
                onSave = { cardId ->
                    val storeName = cards.firstOrNull { it.card.id == cardId }?.card?.storeName
                        ?.ifBlank { "Магазин" } ?: "Магазин"
                    scope.launch {
                        val existing = container.geoRepository.forCard(cardId)
                        if (existing.size >= ru.bereza.megakart.data.GeoRepository.MAX_POINTS_PER_CARD) {
                            android.widget.Toast.makeText(
                                context,
                                "К карте можно привязать не более 10 точек",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        } else {
                            val label = if (existing.isEmpty()) storeName
                            else "$storeName · ${existing.size + 1}"
                            container.geoRepository.add(cardId, sharedPoint, label = label)
                            android.widget.Toast.makeText(
                                context,
                                "Точка сохранена, всего ${existing.size + 1}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    onSharedPointHandled()
                },
                onDismiss = onSharedPointHandled
            )
        }
    }
}

/** Диалог привязки координат, полученных из Яндекс.Карт или 2ГИС. */
@Composable
private fun SharedPointDialog(
    point: GeoPoint,
    cards: List<CardWithDetails>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Привязать точку к карте") },
        text = {
            Column {
                Text(
                    "Координаты %.5f, %.5f. Выберите карту магазина:".format(
                        point.latitude,
                        point.longitude
                    ),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(cards, key = { it.card.id }) { card ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = card.card.id }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected == card.card.id,
                                onClick = { selected = card.card.id }
                            )
                            Text(card.card.storeName, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selected?.let(onSave) },
                enabled = selected != null
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

/** Передача карты: номер и название текстом, без отправки на сервер. */
private fun shareCard(context: Context, card: CardWithDetails) {    val barcode = card.primaryBarcode ?: return
    val text = buildString {
        append(card.card.storeName)
        if (card.card.title.isNotBlank()) append(" · ").append(card.card.title)
        append('\n')
        append(barcode.rawValue)
        append('\n')
        append("Формат: ").append(ru.bereza.megakart.barcode.BarcodeFormats.title(barcode.format))
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, card.card.storeName)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться картой"))
}

/** Поделиться несколькими картами: список «магазин — номер» одним сообщением. */
private fun shareCards(context: Context, cards: List<CardWithDetails>) {
    if (cards.isEmpty()) return
    val text = buildString {
        cards.forEachIndexed { index, card ->
            if (index > 0) append('\n')
            append(card.card.storeName)
            val barcode = card.primaryBarcode
            if (barcode != null) {
                append(": ").append(barcode.rawValue)
            }
            append(" (").append(ru.bereza.megakart.barcode.BarcodeFormats.title(barcode?.format)).append(')')
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Карты из СкидКа")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться картами"))
}

/** Направление переключения вкладок: -1 влево, 1 вправо, 0 — не вкладки. */
private fun tabDirection(from: String?, to: String?): Int {
    val tabs = listOf("main", "categories", "backup", "settings")
    if (from !in tabs || to !in tabs) return 0
    return (tabs.indexOf(to) - tabs.indexOf(from)).coerceIn(-1, 1)
}
