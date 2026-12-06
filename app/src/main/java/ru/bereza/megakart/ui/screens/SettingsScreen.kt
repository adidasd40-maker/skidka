package ru.bereza.megakart.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.ui.theme.LocalGlass
import ru.bereza.megakart.R
import ru.bereza.megakart.data.AppSettings
import ru.bereza.megakart.data.ThemeMode
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.GlassSurface
import kotlinx.coroutines.launch


/** Вариант иконки: идентификатор для IconSwitcher, ресурс и подпись. */
private data class IconChoice(val id: String, val iconRes: Int, val label: String)

private val LIGHT_ICONS = listOf(
    IconChoice("cards", R.drawable.ic_fg_cards, "Карты"),
    IconChoice("barcode", R.drawable.ic_fg_barcode, "Код"),
    IconChoice("wallet", R.drawable.ic_fg_wallet, "Кошелёк"),
    IconChoice("heart", R.drawable.ic_fg_heart, "Избранное")
)

private val DARK_ICONS = listOf(
    IconChoice("cards_dark", R.drawable.ic_fg_cards_dark, "Карты"),
    IconChoice("barcode_dark", R.drawable.ic_fg_barcode_dark, "Код"),
    IconChoice("wallet_dark", R.drawable.ic_fg_wallet_dark, "Кошелёк"),
    IconChoice("heart_dark", R.drawable.ic_fg_heart_dark, "Избранное")
)

private const val RUSTORE_APP_URL = "https://www.rustore.ru/catalog/app/ru.bereza.skidka"
private const val DEVELOPER_APP_PACKAGE = "ru.bereza.srokgodnosti"
private const val DEVELOPER_APP_CHEKOVOD_PACKAGE = "ru.bereza.chekovod"
private const val DEVELOPER_APP_ANTIPLUS_PACKAGE = "ru.antiplus.app"
private const val DEVELOPER_APP_URL = "https://www.rustore.ru/catalog/app/ru.bereza.srokgodnosti"
private const val DEVELOPER_APP_CHEKOVOD_URL = "https://www.rustore.ru/catalog/app/ru.bereza.chekovod"
private const val DEVELOPER_APP_ANTIPLUS_URL = "https://www.rustore.ru/catalog/app/ru.antiplus.app"

/** Открывает установленное приложение, если его нет — карточку в RuStore. */
private fun openAppOrStore(
    context: android.content.Context,
    packageName: String,
    storeUrl: String
) {
    val launch = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launch != null) {
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(launch); true }.getOrDefault(false)
        if (opened) return
    }
    openUrl(context, storeUrl)
}

/** Открывает ссылку во внешнем браузере или в RuStore. */
private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    cardCount: Int,
    cloudConnected: Boolean,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onBoostBrightness: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onNfcPause: (Boolean) -> Unit = {},
    onShowNumber: (Boolean) -> Unit,
    onSearchNotes: (Boolean) -> Unit,
    onGeoEnabled: (Boolean) -> Unit,
    iconVariant: String = "cards",
    onIconChange: (String) -> Unit = {},
    onOpenBackup: () -> Unit,
    onOpenImport: () -> Unit,
    onRefreshArtwork: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDonate: () -> Unit,
    onDeleteAll: () -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var updateLink by remember { mutableStateOf<String?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    // Найденный релиз GitHub: нужен для скачивания APK.
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0) }
    var githubRelease by remember {
        mutableStateOf<ru.bereza.megakart.util.GitHubUpdates.Release?>(null)
    }
    val updateScope = androidx.compose.runtime.rememberCoroutineScope()
    var themeDialog by remember { mutableStateOf(false) }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = { Text("Настройки", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 140.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { GroupTitle("Внешний вид") }
            item {
                SettingsCard {
                    NavigationRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "Тема",
                        subtitle = settings.themeMode.title
                    ) { themeDialog = true }
                }
            }

            item { GroupTitle("Иконка приложения") }
            item {
                SettingsCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "Светлая",
                            fontSize = 11.sp,
                            color = LocalGlass.current.textMuted,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(LIGHT_ICONS) { option ->
                                IconOption(
                                    option.id, iconVariant, onIconChange,
                                    option.iconRes, option.label,
                                    Color(0xFFF1F3F7), Modifier.width(64.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Тёмная",
                            fontSize = 11.sp,
                            color = LocalGlass.current.textMuted,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(DARK_ICONS) { option ->
                                IconOption(
                                    option.id, iconVariant, onIconChange,
                                    option.iconRes, option.label,
                                    Color(0xFF2A2A31), Modifier.width(64.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { GroupTitle("Предъявление карты") }
            item {
                SettingsCard {
                    SwitchRow(
                        icon = Icons.Rounded.SettingsBrightness,
                        title = "Повышать яркость",
                        subtitle = "На экране штрихкода яркость поднимается до максимума",
                        checked = settings.boostBrightness,
                        onCheckedChange = onBoostBrightness
                    )
                    SwitchRow(
                        icon = Icons.Rounded.Contactless,
                        title = "Пауза NFC",
                        subtitle = "Пока приложение открыто, оплата телефоном не сработает",
                        checked = settings.nfcPause,
                        onCheckedChange = onNfcPause
                    )
                    SwitchRow(
                        icon = Icons.Rounded.LightMode,
                        title = "Не гасить экран",
                        subtitle = "Экран остаётся включённым, пока открыт код",
                        checked = settings.keepScreenOn,
                        onCheckedChange = onKeepScreenOn
                    )
                    SwitchRow(
                        icon = Icons.Rounded.Download,
                        title = "Показывать номер под кодом",
                        subtitle = "Если кассир вводит номер вручную",
                        checked = settings.showNumberOnBarcode,
                        onCheckedChange = onShowNumber
                    )
                }
            }

            item { GroupTitle("Поиск") }
            item {
                SettingsCard {
                    SwitchRow(
                        icon = Icons.Rounded.Info,
                        title = "Искать по заметкам",
                        subtitle = "Запрос будет сравниваться и с текстом заметок",
                        checked = settings.searchNotes,
                        onCheckedChange = onSearchNotes
                    )
                }
            }

            item { GroupTitle("Геопозиция") }
            item {
                SettingsCard {
                    SwitchRow(
                        icon = Icons.Rounded.LocationOn,
                        title = "Определять карты рядом",
                        subtitle = "Только при открытии приложения. Координаты точек хранятся на устройстве в зашифрованном виде, GPS не работает в фоне",
                        checked = settings.geoEnabled,
                        onCheckedChange = onGeoEnabled
                    )
                }
            }

            item { GroupTitle("Данные") }
            item {
                SettingsCard {
                    NavigationRow(
                        icon = Icons.Rounded.Cloud,
                        title = "Резервное копирование",
                        subtitle = if (cloudConnected) "Яндекс.Диск подключён" else "Яндекс.Диск не подключён"
                    ) { onOpenBackup() }
                    NavigationRow(
                        icon = Icons.Rounded.Upload,
                        title = "Импорт карт",
                        subtitle = "Stocard, Catima, MyStoCard: ZIP или CSV"
                    ) { onOpenImport() }
                    NavigationRow(
                        icon = Icons.Rounded.Download,
                        title = "Подобрать макеты карт",
                        subtitle = "Заполнить оформление по названиям магазинов"
                    ) { onRefreshArtwork() }

                }
            }

            item { GroupTitle("Приложение") }
            item {
                SettingsCard {
                    NavigationRow(
                        icon = Icons.Rounded.Favorite,
                        title = "Поддержать разработчика",
                        subtitle = "Добровольно"
                    ) { onOpenDonate() }
                    NavigationRow(
                        icon = Icons.Rounded.Star,
                        title = "СкидКа в RuStore",
                        subtitle = "Оценить приложение и проверить обновления"
                    ) { openUrl(context, RUSTORE_APP_URL) }
                    NavigationRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = "Проверить обновления",
                        subtitle = if (checkingUpdate) {
                            "Проверяю…"
                        } else {
                            "Версия ${ru.bereza.megakart.BuildConfig.VERSION_NAME}"
                        }
                    ) {
                        if (checkingUpdate) return@NavigationRow
                        checkingUpdate = true
                        updateScope.launch {
                            // Сначала GitHub Releases: там есть APK и список изменений.
                            val release = kotlinx.coroutines.withContext(
                                kotlinx.coroutines.Dispatchers.IO
                            ) { ru.bereza.megakart.util.GitHubUpdates.latest() }
                            val current = ru.bereza.megakart.BuildConfig.VERSION_NAME
                            checkingUpdate = false
                            if (release == null) {
                                updateMessage = "Не удалось проверить обновления. " +
                                    "Проверьте интернет и попробуйте ещё раз."
                                updateLink = null
                                githubRelease = null
                                return@launch
                            }
                            if (!ru.bereza.megakart.util.GitHubUpdates.isNewer(
                                    release.version,
                                    current
                                )
                            ) {
                                updateMessage = "У вас последняя версия ($current)."
                                updateLink = null
                                githubRelease = null
                                return@launch
                            }
                            githubRelease = release
                            updateMessage = buildString {
                                append("Доступна версия ${release.version}. ")
                                append("У вас $current.")
                                if (release.notes.isNotBlank()) {
                                    append("\n\nЧто нового:\n")
                                    append(release.notes.take(1200))
                                }
                            }
                            updateLink = ru.bereza.megakart.util.GitHubUpdates.RELEASES_PAGE
                        }
                    }
                    NavigationRow(
                        icon = Icons.Rounded.Info,
                        title = "О приложении",
                        subtitle = "СкидКа · БЕРЁЗА"
                    ) { onOpenAbout() }
                    NavigationRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = "Удалить все карты",
                        subtitle = "Локальная коллекция: $cardCount",
                        danger = true
                    ) { confirmDeleteAll = true }
                }
            }

            item { GroupTitle("Ещё приложения разработчика") }
            item {
                SettingsCard {
                    NavigationRow(
                        icon = Icons.Rounded.Download,
                        title = "Годен до",
                        subtitle = "Калькулятор и напоминатель сроков годности"
                    ) { openAppOrStore(context, DEVELOPER_APP_PACKAGE, DEVELOPER_APP_URL) }
                    NavigationRow(
                        icon = Icons.Rounded.Download,
                        title = "Анти+",
                        subtitle = "Подписки и платежи с напоминаниями"
                    ) {
                        openAppOrStore(
                            context,
                            DEVELOPER_APP_ANTIPLUS_PACKAGE,
                            DEVELOPER_APP_ANTIPLUS_URL
                        )
                    }
                    NavigationRow(
                        icon = Icons.Rounded.Download,
                        title = "Чековод",
                        subtitle = "Учёт домашних дел и покупок"
                    ) {
                        openAppOrStore(
                            context,
                            DEVELOPER_APP_CHEKOVOD_PACKAGE,
                            DEVELOPER_APP_CHEKOVOD_URL
                        )
                    }
                }
            }

            item {
                Text(
                    "Все карты хранятся на устройстве. Приложение работает без интернета " +
                        "и не показывает рекламу в основных сценариях.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        }
    }

    if (updateMessage != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { updateMessage = null },
            title = { Text("Обновления") },
            text = { Text(updateMessage!!) },
            confirmButton = {
                val release = githubRelease
                val link = updateLink
                if (release != null) {
                    // Скачиваем APK релиза и отдаём его системному установщику.
                    TextButton(
                        onClick = {
                            if (downloadingUpdate) return@TextButton
                            downloadingUpdate = true
                            downloadProgress = 0
                            updateScope.launch {
                                val apk = kotlinx.coroutines.withContext(
                                    kotlinx.coroutines.Dispatchers.IO
                                ) {
                                    ru.bereza.megakart.util.GitHubUpdates.download(
                                        context,
                                        release
                                    ) { percent ->
                                        downloadProgress = percent
                                    }
                                }
                                downloadingUpdate = false
                                updateMessage = null
                                if (apk == null) {
                                    updateMessage = "Не удалось скачать обновление. " +
                                        "Проверьте интернет и попробуйте ещё раз."
                                    updateLink = ru.bereza.megakart.util.GitHubUpdates.RELEASES_PAGE
                                    return@launch
                                }
                                if (!ru.bereza.megakart.util.GitHubUpdates.install(context, apk)) {
                                    // Нет разрешения на установку — ведём в настройки.
                                    ru.bereza.megakart.util.GitHubUpdates
                                        .openInstallSettings(context)
                                }
                            }
                        }
                    ) {
                        Text(
                            if (downloadingUpdate) "Скачиваю… $downloadProgress%"
                            else "Скачать и установить"
                        )
                    }
                } else if (link != null) {
                    TextButton(
                        onClick = {
                            updateMessage = null
                            openUrl(context, link)
                        }
                    ) { Text("Открыть страницу релизов") }
                } else {
                    TextButton(onClick = { updateMessage = null }) { Text("Понятно") }
                }
            },
            dismissButton = {
                TextButton(onClick = { updateMessage = null }) { Text("Закрыть") }
            }
        )
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text("Тема оформления") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeMode(mode)
                                    themeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.themeMode == mode,
                                onClick = {
                                    onThemeMode(mode)
                                    themeDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(mode.title)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("Закрыть") } }
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Удалить все карты?") },
            text = {
                Text(
                    "С устройства будут удалены все карты ($cardCount). " +
                        "Действие необратимо. Резервные копии на Яндекс.Диске останутся."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAll()
                    confirmDeleteAll = false
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevation = 6
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun NavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    if (danger) MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(13.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun IconOption(
    id: String,
    selectedId: String,
    onSelect: (String) -> Unit,
    iconRes: Int,
    label: String,
    background: Color,
    modifier: Modifier = Modifier
) {
    val active = id == selectedId
    val glass = LocalGlass.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSelect(id) }
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(background)
                .then(
                    if (active) Modifier.border(
                        2.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(16.dp)
                    ) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            fontSize = 10.sp,
            maxLines = 1,
            color = if (active) MaterialTheme.colorScheme.primary else glass.textMuted
        )
    }
}
