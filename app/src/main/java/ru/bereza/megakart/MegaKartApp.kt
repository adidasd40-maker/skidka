package ru.bereza.megakart

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.bereza.megakart.backup.BackupManager
import ru.bereza.megakart.backup.TokenStore
import ru.bereza.megakart.backup.YandexDiskClient
import ru.bereza.megakart.data.CardArtRepository
import ru.bereza.megakart.data.CardRepository
import ru.bereza.megakart.data.GeoRepository
import ru.bereza.megakart.data.RuStoreBilling
import ru.bereza.megakart.util.LocationHelper
import ru.bereza.megakart.data.CatalogRepository
import ru.bereza.megakart.data.ImageStore
import ru.bereza.megakart.data.SecureStore
import ru.bereza.megakart.data.SettingsRepository
import ru.bereza.megakart.data.db.MegaKartDatabase
import ru.bereza.megakart.wear.WearSync
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce

@OptIn(FlowPreview::class)
class MegaKartApp : Application() {

    private companion object {
        /** Пауза, чтобы пачка правок ушла на часы одной отправкой. */
        const val WATCH_SYNC_DEBOUNCE_MS = 1500L
    }

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.scope.launch { container.catalogRepository.ensureSeeded() }
        runCatching { observeCollectionForWatch() }
    }

    /**
     * Держит копию коллекции на часах в актуальном состоянии.
     *
     * Любое изменение базы (новая карта, правка, удаление, избранное)
     * пересобирает снимок и отправляет его в Wear Data Layer. Дебаунс
     * склеивает пачку изменений в одну отправку.
     */
    private fun observeCollectionForWatch() {
        val container = container
        container.scope.launch {
            container.database.cardDao()
                .observeAll()
                .debounce(WATCH_SYNC_DEBOUNCE_MS)
                .collect { cards ->
                    runCatching { WearSync.push(this@MegaKartApp, cards) }
                    runCatching { ru.bereza.megakart.util.CardShortcuts.publish(this@MegaKartApp, cards) }
                }
        }
    }
}

/**
 * Простой контейнер зависимостей: приложение небольшое, поэтому вместо
 * DI-фреймворка используется явная ручная сборка.
 */
class AppContainer(val context: Context) {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Запрос фильтра из другого раздела (например, из экрана категорий). */
    val filterRequest = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    val database: MegaKartDatabase = MegaKartDatabase.get(context)
    val imageStore = ImageStore(context)
    val settingsRepository = SettingsRepository(context)
    val secureStore = SecureStore(context)
    val catalogRepository = CatalogRepository(context, database.storeDao(), database)
    val cardArtRepository = CardArtRepository(context)
    val cardRepository = CardRepository(context, database, imageStore)
    val geoRepository = GeoRepository(database.locationDao())
    val locationHelper = LocationHelper(context)
    val ruStoreBilling = RuStoreBilling(context)

    val tokenStore = TokenStore(secureStore)
    val yandexClient = YandexDiskClient(tokenStore)
    val backupManager = BackupManager(
        context,
        database,
        cardRepository,
        imageStore,
        yandexClient,
        tokenStore,
        settingsRepository
    )
}
