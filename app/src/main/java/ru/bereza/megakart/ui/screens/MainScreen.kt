package ru.bereza.megakart.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.data.CardArtRepository
import ru.bereza.megakart.data.SortMode
import ru.bereza.megakart.data.ViewMode
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.data.db.categoryEmoji
import ru.bereza.megakart.data.db.categoryTitle
import ru.bereza.megakart.data.db.defaultCategories
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.BottomTab
import ru.bereza.megakart.ui.components.CardTile
import ru.bereza.megakart.ui.components.EmptyState
import ru.bereza.megakart.ui.components.GlassAddButton
import ru.bereza.megakart.ui.components.GlassBottomBar
import ru.bereza.megakart.ui.components.GlassChip
import ru.bereza.megakart.ui.components.GlassIconButton
import ru.bereza.megakart.ui.components.GlassSearchField
import ru.bereza.megakart.ui.components.ArtworkImage
import ru.bereza.megakart.ui.components.GlassSurface
import ru.bereza.megakart.ui.components.LocalImage
import ru.bereza.megakart.ui.components.StoreAvatar
import ru.bereza.megakart.ui.components.StoreCardRow
import ru.bereza.megakart.ui.theme.LocalGlass
import ru.bereza.megakart.ui.theme.paletteFor
import ru.bereza.megakart.ui.vm.FAVORITES_FILTER
import ru.bereza.megakart.ui.vm.MainUiState

/**
 * Главный экран: стеклянная коллекция карт. Заголовок, поиск, быстрые фильтры,
 * список строк по 80 dp и плавающая нижняя навигация.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainUiState,
    cardArt: CardArtRepository,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onOpenCard: (String) -> Unit,
    onQuickShow: (String) -> Unit,
    onEditCard: (String) -> Unit,
    onDeleteCard: (String) -> Unit,
    onToggleFavorite: (CardWithDetails) -> Unit,
    onShareCard: (CardWithDetails) -> Unit,
    onMoveCard: (String, Int) -> Unit,
    onSetViewMode: (ViewMode) -> Unit,
    onSetSortMode: (SortMode) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onExportArchive: (android.net.Uri) -> Unit,
    onOpenImport: () -> Unit,
    onShareCards: (List<CardWithDetails>) -> Unit,
    onAdd: () -> Unit
) {
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    // Один тап из меню: сразу диалог «Сохранить в…» с готовым архивом.
    val saveArchiveLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument(
            "application/octet-stream"
        )
    ) { uri -> uri?.let(onExportArchive) }
    var menuOpen by remember { mutableStateOf(false) }
    var actionCard by remember { mutableStateOf<CardWithDetails?>(null) }
    var confirmDelete by remember { mutableStateOf<CardWithDetails?>(null) }
    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Режим выбора включается из меню: в нём тап по плитке отмечает карту,
    // а не открывает её.
    var selectionMode by remember { mutableStateOf(false) }
    var confirmDeleteSelection by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(false)
    val glass = LocalGlass.current

    val onlyFavorites = state.categoryFilter == FAVORITES_FILTER
    val visible = if (onlyFavorites) state.favorites else state.cards
    val usedCategories = remember(state.allCards) { state.allCards.map { it.card.categoryId }.toSet() }
    val storeCount = remember(state.allCards) { state.allCards.map { it.card.storeName }.distinct().size }

    AppBackground {
        if (state.settings.viewMode == ViewMode.GRID) {
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                state = gridState,
                modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 134.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    if (selectionMode) {
                        SelectionHeader(
                            count = selection.size,
                            onClose = {
                    selectionMode = false
                    selection = emptySet()
                },
                            onShare = {
                                onShareCards(state.allCards.filter { it.card.id in selection })
                            },
                            onDelete = { confirmDeleteSelection = true },
                            onMoveUp = {
                                visible.map { it.card.id }
                                    .filter { it in selection }
                                    .forEach { onMoveCard(it, -1) }
                            },
                            onMoveDown = {
                                visible.map { it.card.id }
                                    .filter { it in selection }
                                    .reversed()
                                    .forEach { onMoveCard(it, 1) }
                            },
                        )
                    } else {
                        MainHeader(
                            onOpenImport = onOpenImport,
                            onOpenBackup = onOpenBackup,
                            onOpenSettings = onOpenSettings,
                            onSaveArchive = {
                                saveArchiveLauncher.launch("СкидКа-архив.mkbak")
                            },
                            onSort = { showSortSheet = true },
                            onSelect = {
                    selectionMode = true
                    selection = emptySet()
                }
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassSearchField(
                        query = state.query,
                        onQueryChange = onQueryChange,
                        placeholder = "Поиск карты"
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    MainFilters(
                        state = state,
                        onlyFavorites = onlyFavorites,
                        usedCategories = usedCategories,
                        storeCount = storeCount,
                        onCategoryChange = onCategoryChange,
                        onOpenCategories = onOpenCategories
                    )
                }
                if (state.geo.nearby.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        NearbyBanner(state = state, cardArt = cardArt, onOpenCard = onOpenCard)
                    }
                }
                when {
                    state.totalCards == 0 && !state.loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyCollection(onAdd = onAdd)
                    }
                    visible.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            title = "Ничего не найдено",
                            message = "Измените запрос или сбросьте фильтр.",
                            action = {
                                TextButton(onClick = {
                                    onQueryChange("")
                                    onCategoryChange("")
                                }) { Text("Сбросить фильтры") }
                            }
                        )
                    }
                    else -> items(visible, key = { it.card.id }) { card ->
                        CardTile(
                            card = card,
                            repository = cardArt,
                            modifier = Modifier.aspectRatio(1.58f).animateItem(),
                            selected = card.card.id in selection,
                            onClick = {
                                if (selectionMode) selection = selection.toggle(card.card.id)
                                else onOpenCard(card.card.id)
                            },
                            onLongClick = {
                                // Долгое нажатие — сразу полноэкранный код, чтобы в
                                // магазине хватило одного действия. В режиме выбора
                                // жест по-прежнему отмечает карты.
                                if (selectionMode) selection = selection.toggle(card.card.id)
                                else onQuickShow(card.card.id)
                            }
                        )
                    }
                }
            }
        } else {
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 134.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    if (selectionMode) {
                        SelectionHeader(
                            count = selection.size,
                            onClose = {
                    selectionMode = false
                    selection = emptySet()
                },
                            onShare = {
                                onShareCards(state.allCards.filter { it.card.id in selection })
                            },
                            onDelete = { confirmDeleteSelection = true },
                            onMoveUp = {
                                visible.map { it.card.id }
                                    .filter { it in selection }
                                    .forEach { onMoveCard(it, -1) }
                            },
                            onMoveDown = {
                                visible.map { it.card.id }
                                    .filter { it in selection }
                                    .reversed()
                                    .forEach { onMoveCard(it, 1) }
                            },
                        )
                    } else {
                        MainHeader(
                            onOpenImport = onOpenImport,
                            onOpenBackup = onOpenBackup,
                            onOpenSettings = onOpenSettings,
                            onSaveArchive = {
                                saveArchiveLauncher.launch("СкидКа-архив.mkbak")
                            },
                            onSort = { showSortSheet = true },
                            onSelect = {
                    selectionMode = true
                    selection = emptySet()
                }
                        )
                    }
                }
                item {
                    GlassSearchField(
                        query = state.query,
                        onQueryChange = onQueryChange,
                        placeholder = "Поиск карты"
                    )
                }
                item {
                    MainFilters(
                        state = state,
                        onlyFavorites = onlyFavorites,
                        usedCategories = usedCategories,
                        storeCount = storeCount,
                        onCategoryChange = onCategoryChange,
                        onOpenCategories = onOpenCategories
                    )
                }
                if (state.geo.nearby.isNotEmpty()) {
                    item {
                        NearbyBanner(state = state, cardArt = cardArt, onOpenCard = onOpenCard)
                    }
                }
                when {
                    state.totalCards == 0 && !state.loading -> item {
                        EmptyCollection(onAdd = onAdd)
                    }
                    visible.isEmpty() -> item {
                        EmptyState(
                            title = "Ничего не найдено",
                            message = "Измените запрос или сбросьте фильтр.",
                            action = {
                                TextButton(onClick = {
                                    onQueryChange("")
                                    onCategoryChange("")
                                }) { Text("Сбросить фильтры") }
                            }
                        )
                    }
                    else -> items(visible, key = { it.card.id }) { card ->
                        StoreCardRow(
                            modifier = Modifier.animateItem(),
                            card = card,
                            cardArt = cardArt,
                            selected = card.card.id in selection,
                            nearbyMeters = state.nearbyDistance(card.card.id),
                            onClick = {
                                if (selectionMode) selection = selection.toggle(card.card.id)
                                else onOpenCard(card.card.id)
                            },
                            onLongClick = {
                                // Долгое нажатие — сразу полноэкранный код, чтобы в
                                // магазине хватило одного действия. В режиме выбора
                                // жест по-прежнему отмечает карты.
                                if (selectionMode) selection = selection.toggle(card.card.id)
                                else onQuickShow(card.card.id)
                            }
                        )
                    }
                }
            }
        }

        // Плавающая кнопка добавления: справа над панелью, как в Telegram.
        // Прячется при прокрутке вниз, появляется при прокрутке вверх.
        GlassAddButton(
            visible = true,
            onAdd = onAdd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 104.dp)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            GlassBottomBar(
                selected = BottomTab.CARDS,
                onSelect = { tab ->
                    when (tab) {
                        BottomTab.CARDS -> Unit
                        BottomTab.CATEGORIES -> onOpenCategories()
                        BottomTab.BACKUP -> onOpenBackup()
                        BottomTab.SETTINGS -> onOpenSettings()
                    }
                }
            )
        }
    }


    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(bottom = 28.dp)) {
                Text(
                    "Вид коллекции",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChoiceIcon(
                        icon = Icons.AutoMirrored.Rounded.List,
                        label = "Список",
                        selected = state.settings.viewMode == ViewMode.LIST,
                        modifier = Modifier.weight(1f)
                    ) { onSetViewMode(ViewMode.LIST) }
                    ChoiceIcon(
                        icon = Icons.Rounded.GridView,
                        label = "Сетка",
                        selected = state.settings.viewMode == ViewMode.GRID,
                        modifier = Modifier.weight(1f)
                    ) { onSetViewMode(ViewMode.GRID) }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
                Text(
                    "Сортировка",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 20.dp, bottom = 4.dp)
                )
                SortMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSetSortMode(mode)
                                showSortSheet = false
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.settings.sortMode == mode,
                            onClick = {
                                onSetSortMode(mode)
                                showSortSheet = false
                            }
                        )
                        Text(mode.title)
                    }
                }
            }
        }
    }

    if (confirmDeleteSelection) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSelection = false },
            title = { Text("Удалить выбранные карты?") },
            text = {
                Text(
                    "Будет удалено " + selection.size + " " + ru.bereza.megakart.util.Format.plural(
                        selection.size, "карта", "карты", "карт"
                    ) + " с этого устройства. Действие нельзя отменить."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selection
                    selection = emptySet()
                    confirmDeleteSelection = false
                    ids.forEach { onDeleteCard(it) }
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelection = false }) { Text("Отмена") }
            }
        )
    }
    actionCard?.let { card ->
        ModalBottomSheet(
            onDismissRequest = { actionCard = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(bottom = 28.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val palette = paletteFor(card.card.paletteId)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                Brush.linearGradient(listOf(palette.start, palette.end)),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            card.card.storeName.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(card.card.storeName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            categoryTitle(card.card.categoryId),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                ActionRow(Icons.Rounded.OpenInNew, "Открыть карту") {
                    actionCard = null; onOpenCard(card.card.id)
                }
                ActionRow(Icons.Rounded.Edit, "Изменить") {
                    actionCard = null; onEditCard(card.card.id)
                }
                ActionRow(
                    Icons.Rounded.Star,
                    if (card.card.favorite) "Убрать из избранного" else "В избранное"
                ) {
                    actionCard = null; onToggleFavorite(card)
                }
                ActionRow(Icons.Rounded.Share, "Поделиться") {
                    actionCard = null; onShareCard(card)
                }
                ActionRow(Icons.Rounded.KeyboardArrowUp, "Переместить вверх") {
                    actionCard = null; onMoveCard(card.card.id, -1)
                }
                ActionRow(Icons.Rounded.KeyboardArrowDown, "Переместить вниз") {
                    actionCard = null; onMoveCard(card.card.id, 1)
                }
                ActionRow(Icons.Rounded.Delete, "Удалить", danger = true) {
                    actionCard = null; confirmDelete = card
                }
            }
        }
    }

    confirmDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Удалить карту?") },
            text = { Text("Карта «${card.card.storeName}» будет удалена с этого устройства.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCard(card.card.id)
                    confirmDelete = null
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Отмена") }
            }
        )
    }
}

private fun gridHeight(count: Int): androidx.compose.ui.unit.Dp {
    val rows = (count + 1) / 2
    return (rows * 190).dp + ((rows - 1) * 12).dp
}

/** Верхняя часть главного экрана: название, подпись и меню действий. */
@Composable
private fun MainHeader(
    onOpenImport: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveArchive: () -> Unit,
    onSort: () -> Unit,
    onSelect: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val glass = LocalGlass.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    ) { append("Скид") }
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(color = Color(0xFF8DB8FF))
                    ) { append("Ка") }
                },
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Все ваши карты в одном месте",
                fontSize = 12.sp,
                color = glass.textMuted
            )
        }
        Box {
            GlassIconButton(Icons.Rounded.MoreVert, "Меню") { menuOpen = true }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Сохранить архив") },
                    onClick = { menuOpen = false; onSaveArchive() },
                    leadingIcon = { Icon(Icons.Rounded.FileDownload, null) }
                )
                DropdownMenuItem(
                    text = { Text("Импорт карт") },
                    onClick = { menuOpen = false; onOpenImport() },
                    leadingIcon = { Icon(Icons.Rounded.FileDownload, null) }
                )
                DropdownMenuItem(
                    text = { Text("Резервная копия") },
                    onClick = { menuOpen = false; onOpenBackup() },
                    leadingIcon = { Icon(Icons.Rounded.Cloud, null) }
                )
                DropdownMenuItem(
                    text = { Text("Настройки") },
                    onClick = { menuOpen = false; onOpenSettings() },
                    leadingIcon = { Icon(Icons.Rounded.Settings, null) }
                )
                DropdownMenuItem(
                    text = { Text("Сортировка и вид") },
                    onClick = { menuOpen = false; onSort() },
                    leadingIcon = { Icon(Icons.Rounded.Sort, null) }
                )
                DropdownMenuItem(
                    text = { Text("Выбрать карты") },
                    onClick = { menuOpen = false; onSelect() },
                    leadingIcon = { Icon(Icons.Rounded.Checklist, null) }
                )
            }
        }
    }
}

/** Быстрые фильтры: все карты, избранные, категории и переход к магазинам. */
@Composable
private fun MainFilters(
    state: MainUiState,
    onlyFavorites: Boolean,
    usedCategories: Set<String>,
    storeCount: Int,
    onCategoryChange: (String) -> Unit,
    onOpenCategories: () -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            GlassChip(
                label = "Все",
                count = state.totalCards,
                selected = state.categoryFilter.isBlank() && !onlyFavorites
            ) { onCategoryChange("") }
        }
        item {
            GlassChip(
                label = "Без фото",
                count = state.cards.count { it.images.isEmpty() },
                selected = state.categoryFilter ==
                    ru.bereza.megakart.ui.vm.NO_PHOTO_FILTER
            ) {
                onCategoryChange(
                    ru.bereza.megakart.ui.vm.NO_PHOTO_FILTER
                )
            }
        }
        item {
            GlassChip(
                label = "Истекают",
                count = state.cards.count { details ->
                    val expires = details.card.expiresAt
                    expires != null && expires <= System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000
                },
                selected = state.categoryFilter ==
                    ru.bereza.megakart.ui.vm.EXPIRING_FILTER
            ) {
                onCategoryChange(
                    ru.bereza.megakart.ui.vm.EXPIRING_FILTER
                )
            }
        }
        item {
            GlassChip(
                label = "Избранные",
                count = state.favorites.size,
                selected = onlyFavorites
            ) { onCategoryChange(if (onlyFavorites) "" else FAVORITES_FILTER) }
        }
        items(defaultCategories.filter { it.id in usedCategories }, key = { it.id }) { category ->
            GlassChip(
                label = "${category.emoji} ${category.title}",
                selected = state.categoryFilter == category.id
            ) {
                onCategoryChange(if (state.categoryFilter == category.id) "" else category.id)
            }
        }
        item {
            GlassChip(label = "Магазины", count = storeCount, selected = false) {
                onOpenCategories()
            }
        }
    }
}

/** Плашка «Рядом с вами»: карты, к точке которых пользователь сейчас близко. */
@Composable
private fun NearbyBanner(
    state: MainUiState,
    cardArt: CardArtRepository,
    onOpenCard: (String) -> Unit
) {
    val glass = LocalGlass.current
    val byId = remember(state.allCards) { state.allCards.associateBy { it.card.id } }
    val hits = state.geo.nearby
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visible = if (expanded) hits else hits.take(3)

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        strong = true,
        elevation = 8
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Рядом с вами",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${hits.size} " + ru.bereza.megakart.util.Format.plural(
                        hits.size, "магазин", "магазина", "магазинов"
                    ),
                    fontSize = 12.sp,
                    color = glass.textMuted
                )
            }

            visible.forEachIndexed { index, hit ->
                val card = byId[hit.cardId] ?: return@forEachIndexed
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        thickness = 1.dp,
                        color = glass.border.copy(alpha = 0.35f)
                    )
                }
                NearbyRow(
                    card = card,
                    cardArt = cardArt,
                    meters = hit.distanceMeters,
                    onClick = { onOpenCard(hit.cardId) }
                )
            }

            if (hits.size > 3) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                    thickness = 1.dp,
                    color = glass.border.copy(alpha = 0.35f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (expanded) "Свернуть" else "Ещё ${hits.size - 3} рядом",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Одна строка «рядом»: мини-обложка, название, расстояние и категория. */
@Composable
private fun NearbyRow(
    card: CardWithDetails,
    cardArt: CardArtRepository,
    meters: Double,
    onClick: () -> Unit
) {
    val glass = LocalGlass.current
    val palette = paletteFor(card.card.paletteId)
    val coverFile = ru.bereza.megakart.util.AppFiles.resolve(
        androidx.compose.ui.platform.LocalContext.current,
        card.frontImage?.path
    )
    val customFile = ru.bereza.megakart.util.AppFiles.resolve(
        androidx.compose.ui.platform.LocalContext.current,
        card.card.customArt
    )
    val distance = if (meters < 1000) "${meters.toInt()} м"
    else String.format("%.1f", meters / 1000).replace('.', ',') + " км"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(palette.start, palette.end)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (card.card.artworkAsset != null) {
                ArtworkImage(
                    repository = cardArt,
                    assetPath = card.card.artworkAsset,
                    modifier = Modifier.fillMaxSize(),
                    scrim = false
                )
            } else if (coverFile != null) {
                LocalImage(file = coverFile, modifier = Modifier.fillMaxSize())
            } else {
                Text(
                    card.card.storeName.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                card.card.storeName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "$distance · " + ru.bereza.megakart.data.db.categoryTitle(card.card.categoryId),
                fontSize = 12.sp,
                color = glass.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = glass.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
@Composable
private fun EmptyCollection(onAdd: () -> Unit) {
    val glass = LocalGlass.current
    GlassSurface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(24.dp),
        elevation = 10
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                            )
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Здесь появятся ваши карты",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Добавьте первую карту: отсканируйте код, выберите магазин " +
                    "или введите номер вручную.",
                fontSize = 13.sp,
                color = glass.textMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Добавить карту", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            title,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ChoiceIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            fontSize = 12.sp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Переключает карту в наборе выбранных. */
private fun Set<String>.toggle(id: String): Set<String> {
    val copy = toMutableSet()
    if (!copy.add(id)) copy.remove(id)
    return copy
}

/** Верхняя панель режима выбора: сколько выбрано, поделиться, удалить. */
@Composable
private fun SelectionHeader(
    count: Int,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "Отменить выбор")
        }
        Text(
            "$count " + ru.bereza.megakart.util.Format.plural(count, "карта", "карты", "карт"),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onMoveUp) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Переместить выше")
        }
        IconButton(onClick = onMoveDown) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Переместить ниже")
        }
        IconButton(onClick = onShare) {
            Icon(Icons.Rounded.Share, contentDescription = "Поделиться выбранными")
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = "Удалить выбранные",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}