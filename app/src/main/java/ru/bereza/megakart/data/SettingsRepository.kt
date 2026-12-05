package ru.bereza.megakart.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "megakart_settings")

enum class ViewMode { GRID, LIST }

enum class SortMode(val title: String) {
    CUSTOM("Вручную"),
    NAME("По названию"),
    ADDED("По дате добавления"),
    LAST_USED("По последнему использованию")
}

enum class ThemeMode(val title: String) {
    SYSTEM("Как в системе"),
    LIGHT("Светлая"),
    DARK("Тёмная")
}

data class AppSettings(
    /** Передавать штрихкод карты на часы Wear OS. */
    val watchBarcodeSync: Boolean = true,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortMode: SortMode = SortMode.CUSTOM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val boostBrightness: Boolean = true,
    val keepScreenOn: Boolean = true,
    val showNumberOnBarcode: Boolean = true,
    val barcodeScale: Float = 1f,
    val autoBackupEnabled: Boolean = true,
    val backupWifiOnly: Boolean = false,
    val lastBackupAt: Long = 0L,
    val lastBackupCards: Int = 0,
    val lastBackupBytes: Long = 0L,
    val lastSyncAt: Long = 0L,
    val onboardingShown: Boolean = false,
    val categoryFilter: String = "",
    val searchNotes: Boolean = true,
    /** Точечное определение «карт рядом» при открытии приложения. */
    val geoEnabled: Boolean = true,
    val geoRadiusMeters: Int = 45,
    /** Выбранная иконка приложения: cards, barcode, wallet, heart. */
    val iconVariant: String = "cards",
    /**
     * Пауза NFC, пока приложение на экране: контроллер переводится в режим
     * чтения, поэтому бесконтактная оплата не срабатывает на кассе.
     */
    val nfcPause: Boolean = false
)

class SettingsRepository(private val context: Context) {

    /**
     * Последние прочитанные настройки. Нужны там, где значение требуется
     * синхронно — например, при входе экрана в фокус, чтобы решить,
     * ставить ли NFC на паузу.
     */
    @Volatile
    var cached: AppSettings = AppSettings()
        private set

    private object Keys {
        val viewMode = stringPreferencesKey("view_mode")
        val sortMode = stringPreferencesKey("sort_mode")
        val themeMode = stringPreferencesKey("theme_mode")
        val boostBrightness = booleanPreferencesKey("boost_brightness")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val showNumber = booleanPreferencesKey("show_number")
    val watchBarcodeSync = booleanPreferencesKey("watch_barcode_sync")
        val barcodeScale = floatPreferencesKey("barcode_scale")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val wifiOnly = booleanPreferencesKey("backup_wifi_only")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val lastBackupCards = intPreferencesKey("last_backup_cards")
        val lastBackupBytes = longPreferencesKey("last_backup_bytes")
        val lastSyncAt = longPreferencesKey("last_sync_at")
        val onboarding = booleanPreferencesKey("onboarding_shown")
        val categoryFilter = stringPreferencesKey("category_filter")
        val searchNotes = booleanPreferencesKey("search_notes")
        val geoEnabled = booleanPreferencesKey("geo_enabled")
        val geoRadius = intPreferencesKey("geo_radius")
        val iconVariant = stringPreferencesKey("icon_variant")
        val nfcPause = booleanPreferencesKey("nfc_pause")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            viewMode = runCatching { ViewMode.valueOf(p[Keys.viewMode] ?: "LIST") }.getOrDefault(ViewMode.LIST),
            sortMode = runCatching { SortMode.valueOf(p[Keys.sortMode] ?: "CUSTOM") }.getOrDefault(SortMode.CUSTOM),
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.themeMode] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            boostBrightness = p[Keys.boostBrightness] ?: true,
            keepScreenOn = p[Keys.keepScreenOn] ?: true,
            showNumberOnBarcode = p[Keys.showNumber] ?: true,
    watchBarcodeSync = p[Keys.watchBarcodeSync] ?: true,
            barcodeScale = p[Keys.barcodeScale] ?: 1f,
            autoBackupEnabled = p[Keys.autoBackup] ?: true,
            backupWifiOnly = p[Keys.wifiOnly] ?: false,
            lastBackupAt = p[Keys.lastBackupAt] ?: 0L,
            lastBackupCards = p[Keys.lastBackupCards] ?: 0,
            lastBackupBytes = p[Keys.lastBackupBytes] ?: 0L,
            lastSyncAt = p[Keys.lastSyncAt] ?: 0L,
            onboardingShown = p[Keys.onboarding] ?: false,
            categoryFilter = p[Keys.categoryFilter] ?: "",
            searchNotes = p[Keys.searchNotes] ?: true,
            geoEnabled = p[Keys.geoEnabled] ?: true,
            geoRadiusMeters = p[Keys.geoRadius] ?: 45,
            iconVariant = p[Keys.iconVariant] ?: "cards",
            nfcPause = p[Keys.nfcPause] ?: false
        ).also { cached = it }
    }

    suspend fun setViewMode(mode: ViewMode) = edit { it[Keys.viewMode] = mode.name }
    suspend fun setSortMode(mode: SortMode) = edit { it[Keys.sortMode] = mode.name }
    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.themeMode] = mode.name }
    suspend fun setBoostBrightness(value: Boolean) = edit { it[Keys.boostBrightness] = value }
    suspend fun setKeepScreenOn(value: Boolean) = edit { it[Keys.keepScreenOn] = value }
    suspend fun setShowNumber(value: Boolean) = edit { it[Keys.showNumber] = value }

    /** Включение передачи штрихкода на часы (аудит A-04). */
    suspend fun setWatchBarcodeSync(value: Boolean) = edit { it[Keys.watchBarcodeSync] = value }
    suspend fun setBarcodeScale(value: Float) = edit { it[Keys.barcodeScale] = value }
    suspend fun setAutoBackup(value: Boolean) = edit { it[Keys.autoBackup] = value }
    suspend fun setBackupWifiOnly(value: Boolean) = edit { it[Keys.wifiOnly] = value }
    suspend fun setOnboardingShown(value: Boolean) = edit { it[Keys.onboarding] = value }
    suspend fun setCategoryFilter(value: String) = edit { it[Keys.categoryFilter] = value }
    suspend fun setSearchNotes(value: Boolean) = edit { it[Keys.searchNotes] = value }
    suspend fun setGeoEnabled(value: Boolean) = edit { it[Keys.geoEnabled] = value }
    suspend fun setGeoRadius(value: Int) = edit { it[Keys.geoRadius] = value.coerceIn(20, 300) }

    suspend fun setIconVariant(value: String) = edit { it[Keys.iconVariant] = value }

    suspend fun setNfcPause(value: Boolean) = edit { it[Keys.nfcPause] = value }

    suspend fun recordBackup(at: Long, cards: Int, bytes: Long) = edit {
        it[Keys.lastBackupAt] = at
        it[Keys.lastBackupCards] = cards
        it[Keys.lastBackupBytes] = bytes
        it[Keys.lastSyncAt] = at
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsStore.edit { block(it) }
    }
}
