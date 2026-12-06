package ru.bereza.megakart.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ru.bereza.megakart.MegaKartApp
import ru.bereza.megakart.data.db.CardWithDetails
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

/** Карта для виджета: уже готовые к показу данные. */
data class WidgetCardData(
    val id: String,
    val name: String,
    val cover: Bitmap?,
    val paletteId: String
)

/**
 * Единый источник данных для всех виджетов (сетка, список, избранное).
 *
 * Логика обложек и сортировки живёт здесь, чтобы виджеты не расходились
 * между собой: свой макет → выбранный макет → подбор по магазину.
 */
object CardWidgetData {

    /** Предельная ширина обложки в виджете: тяжёлые битмапы там не нужны. */
    private const val COVER_SIZE = 192

    /**
     * Кэш готовых битмапов на время жизни процесса. Ключ — путь обложки,
     * поэтому повторная перерисовка виджета не декодирует картинки заново.
     * Размер ограничен, чтобы 200 карт не держали в памяти мегабайты.
     */
    private val coverCache = object : LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private const val MAX_CACHE_ENTRIES = 120

    /**
     * Порядок карт: избранные первыми, затем недавно использованные,
     * затем по ручному порядку. Частоту открытий не выдумываем —
     * в базе есть только `lastUsedAt` и `sortOrder`.
     */
    fun ordered(cards: List<CardWithDetails>): List<CardWithDetails> =
        cards.sortedWith(
            compareByDescending<CardWithDetails> { it.card.favorite }
                .thenByDescending { it.card.lastUsedAt }
                .thenBy { it.card.sortOrder }
        )

    /**
     * Загружает карты для виджета. [favoritesOnly] — только избранные.
     * Возвращает пустой список, если приложение ещё не инициализировано.
     */
    fun load(context: Context, favoritesOnly: Boolean = false): List<WidgetCardData> {
        val container = runCatching {
            (context.applicationContext as MegaKartApp).container
        }.getOrNull() ?: return emptyList()

        val all = runCatching {
            runBlocking { container.cardRepository.cards.first() }
        }.getOrDefault(emptyList())

        val list = if (favoritesOnly) all.filter { it.card.favorite } else all
        return ordered(list).map { item -> toData(context, item, container) }
    }

    private fun toData(
        context: Context,
        item: CardWithDetails,
        container: ru.bereza.megakart.AppContainer
    ): WidgetCardData {
        val bitmap = coverOf(context, item, container)
        val software = if (bitmap != null && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        return WidgetCardData(
            id = item.card.id,
            name = item.card.storeName,
            cover = software,
            paletteId = item.card.paletteId
        )
    }

    /** Обложка: свой снимок → выбранный макет → фирменный по названию магазина. */
    private fun coverOf(
        context: Context,
        item: CardWithDetails,
        container: ru.bereza.megakart.AppContainer
    ): Bitmap? {
        val customFile = ru.bereza.megakart.util.AppFiles.resolve(context, item.card.customArt)
        if (customFile != null) {
            runCatching { BitmapFactory.decodeFile(customFile.absolutePath) }
                .getOrNull()
                ?.let { return it }
        }
        val coverPath = item.card.artworkAsset ?: item.frontImage?.path
        cached(coverPath) { container.cardArtRepository.load(coverPath, COVER_SIZE) }
            ?.let { return it }
        // Макета нет — подбираем по названию, чтобы не было пустого цветного квадрата.
        val suggested = runCatching {
            runBlocking {
                container.cardArtRepository.defaultFor(item.card.storeId, item.card.storeName)
            }
        }.getOrNull() ?: return null
        return cached(suggested) { container.cardArtRepository.load(suggested, COVER_SIZE) }
    }

    /** Берёт обложку из кэша или загружает один раз. */
    private fun cached(
        key: String?,
        loader: () -> Bitmap?
    ): Bitmap? {
        if (key.isNullOrBlank()) return null
        synchronized(coverCache) { coverCache[key] }?.let { return it }
        val loaded = runCatching(loader).getOrNull() ?: return null
        synchronized(coverCache) { coverCache[key] = loaded }
        return loaded
    }
}
