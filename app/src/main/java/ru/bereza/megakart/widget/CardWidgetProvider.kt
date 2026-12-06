package ru.bereza.megakart.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import ru.bereza.megakart.MegaKartApp
import ru.bereza.megakart.R
import ru.bereza.megakart.ui.MainActivity

/**
 * Виджет с картами.
 *
 * Разметка статичная (8 ячеек), а не GridView: на некоторых лаунчерах
 * клики внутри коллекций RemoteViews не доходят до приложения, поэтому
 * каждая плитка получает собственный PendingIntent с номером карты —
 * так тап открывает именно эту карту на любой версии Android.
 *
 * Число видимых ячеек и колонок зависит от размера виджета: лишние
 * ячейки скрываются, поэтому виджет аккуратно выглядит и в 1×1, и в 4×2.
 */
open class CardWidgetProvider : AppWidgetProvider() {

    /** true — виджет показывает только избранные карты. */
    protected open val onlyFavorites: Boolean = false

    /** true — показывать ячейку «Добавить». В избранном она не нужна. */
    // Кнопка «Добавить» убрана из основной сетки: добавление — в приложении.
    protected open val showAddTile: Boolean = false

    /** Разметка виджета: обычная сетка или сетка со страницами. */
    protected open val layoutRes: Int = R.layout.widget_cards

    /** true — внизу показываетс�� строка листания страниц. */
    protected open val paged: Boolean = false

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id -> draw(context, appWidgetManager, id) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        draw(context, appWidgetManager, appWidgetId)
    }

    private fun draw(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, layoutRes)
        val options = runCatching { manager.getAppWidgetOptions(widgetId) }.getOrDefault(Bundle())
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 150)

        val cards = loadCards(context)
        val density = context.resources.displayMetrics.density
        val widthPx = (widthDp * density).toInt()
        val heightPx = (heightDp * density).toInt()

        // ШАГ 1. Сколько карт помещается при той же ширине плитки, что в 1×N.
        // Считаем по высоте: одна карта занимает плитку + просвет.
        val gapPx = (8 * density).toInt()
        val minTileW = (MIN_TILE_DP * density).toInt()
        val baseTileH = (minTileW / CARD_ASPECT).toInt()

        // Внутри контейнера: поля 10 + 10.
        val usableWidth = (widthPx - 20 * density).coerceAtLeast(minTileW.toFloat())
        val usableHeight = (heightPx - 20 * density).coerceAtLeast(baseTileH.toFloat())

        val rows = (usableHeight / (baseTileH + gapPx)).toInt().coerceIn(1, 4)

        // ШАГ 2. Сколько плиток влезает в ряд при минимальной ширине.
        val naturalColumns = (usableWidth / minTileW).toInt().coerceIn(1, 5)

        // Рядов больше одного — значит виджет стал выше, и карт в него
        // помещается больше. Колонки оставляем такими, сколько влезает:
        // раньше здесь отменялось деление при малом числе карт, из-за этого
        // плитки растягивались в полоски.
        val columns = naturalColumns

        val capacity = (columns * rows).coerceAtLeast(1)
        val cellWidth = (usableWidth / columns).toInt()
        val cellHeight = (usableHeight / rows).toInt()

        // Плитка занимает ячейку целиком. Пропорцию карты держит сама плитка:
        // широкую ячейку она заполняет по ширине и обрезает по высоте,
        // поэтому карты не превращаются в полоски в 1×N.
        val tileW = cellWidth.coerceAtLeast(48)
        val tileH = cellHeight.coerceAtLeast(48)

        // Для постраничного виджета берём только карты текущей страницы.
        val visibleCards = if (paged) {
            val perPage = capacity.coerceAtLeast(1)
            val pages = ((cards.size + perPage - 1) / perPage).coerceAtLeast(1)
            val current = runCatching {
                manager.getAppWidgetOptions(widgetId).getInt(EXTRA_PAGE, 0)
            }.getOrDefault(0).coerceIn(0, pages - 1)
            currentPage[widgetId] = current
            cards.drop(current * perPage).take(perPage)
        } else {
            cards
        }

        val slots = mutableListOf<WidgetSlot>()
        if (showAddTile) {
            // Последняя ячейка — «Добавить», остальные занимают карты.
            visibleCards.take((capacity - 1).coerceAtLeast(1))
                .forEach { slots.add(WidgetSlot.Card(it)) }
            slots.add(WidgetSlot.Add)
        } else {
            // Без кнопки «Добавить» все ячейки отдаём картам.
            visibleCards.take(capacity).forEach { slots.add(WidgetSlot.Card(it)) }
        }

        val rowIds = intArrayOf(
            R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3,
            R.id.widget_row_4, R.id.widget_row_5
        )
        rowIds.forEachIndexed { index, rowId ->
            views.setViewVisibility(rowId, if (index < rows) View.VISIBLE else View.GONE)
        }

        val used = mutableMapOf<Int, WidgetSlot>()
        slots.forEachIndexed { index, slot ->
            val row = index / columns
            val column = index % columns
            if (row < rows) used[row * 5 + column] = slot
        }

        var slotIndex = 0
        for (row in 0 until 5) {
            for (column in 0 until 5) {
                val viewId = slotIds[row][column]
                val index = row * 5 + column
                val slot = used[index]
                when {
                    row >= rows || column >= columns ->
                        views.setViewVisibility(viewId, View.GONE)

                    slot == null ->
                        views.setViewVisibility(viewId, View.INVISIBLE)

                    else -> {
                        val bitmap = when (slot) {
                            is WidgetSlot.Card ->
                                WidgetTiles.cardTile(context, slot.card, tileW, tileH)
                            WidgetSlot.Add -> WidgetTiles.addTile(context, tileW, tileH)
                        }
                        views.setViewVisibility(viewId, View.VISIBLE)
                        views.setImageViewBitmap(viewId, bitmap)
                        views.setOnClickPendingIntent(
                            viewId,
                            pendingIntent(context, widgetId, index, slot)
                        )
                    }
                }
                slotIndex++
            }
        }

        if (paged) {
            val perPage = capacity.coerceAtLeast(1)
            val pages = ((cards.size + perPage - 1) / perPage).coerceAtLeast(1)
            val current = currentPage[widgetId] ?: 0
            views.setTextViewText(R.id.widget_page_label, "${current + 1} / $pages")
            // Стрелки по кругу: с последней страницы — на первую.
            views.setOnClickPendingIntent(
                R.id.widget_prev,
                pageIntent(context, widgetId, (current - 1 + pages) % pages)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                pageIntent(context, widgetId, (current + 1) % pages)
            )
            views.setViewVisibility(
                R.id.widget_pager_bar,
                if (pages > 1) View.VISIBLE else View.INVISIBLE
            )
        }

        manager.updateAppWidget(widgetId, views)
    }

    /** Перелистывание страницы: перерисовываем только этот виджет. */
    private fun pageIntent(context: Context, widgetId: Int, page: Int): PendingIntent {
        val intent = Intent(context, PagedCardsWidgetProvider::class.java).apply {
            action = ACTION_PAGE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(EXTRA_PAGE, page)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        // У каждой стрелки свой запрос: иначе «назад» и «вперёд» перетрут друг друга.
        return PendingIntent.getBroadcast(
            context,
            widgetId * 10 + if (page >= 0) page else 0,
            intent,
            flags
        )
    }


    /** Идентификаторы ячеек: 5 рядов по 5. */
    private val slotIds: Array<IntArray> = arrayOf(
        intArrayOf(
            R.id.widget_slot_0, R.id.widget_slot_1, R.id.widget_slot_2,
            R.id.widget_slot_3, R.id.widget_slot_4
        ),
        intArrayOf(
            R.id.widget_slot_5, R.id.widget_slot_6, R.id.widget_slot_7,
            R.id.widget_slot_8, R.id.widget_slot_9
        ),
        intArrayOf(
            R.id.widget_slot_10, R.id.widget_slot_11, R.id.widget_slot_12,
            R.id.widget_slot_13, R.id.widget_slot_14
        ),
        intArrayOf(
            R.id.widget_slot_15, R.id.widget_slot_16, R.id.widget_slot_17,
            R.id.widget_slot_18, R.id.widget_slot_19
        ),
        intArrayOf(
            R.id.widget_slot_20, R.id.widget_slot_21, R.id.widget_slot_22,
            R.id.widget_slot_23, R.id.widget_slot_24
        )
    )

    private fun pendingIntent(
        context: Context,
        widgetId: Int,
        index: Int,
        slot: WidgetSlot
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when (slot) {
                is WidgetSlot.Card -> putExtra(EXTRA_CARD_ID, slot.card.id)
                WidgetSlot.Add -> putExtra(EXTRA_OPEN_ADD, true)
            }
        }
        val immutable = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getActivity(
            context,
            widgetId * 100 + index,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutable
        )
    }

    @Suppress("UNUSED_PARAMETER")
    protected open fun filterCards(
        all: List<ru.bereza.megakart.data.db.CardWithDetails>
    ): List<ru.bereza.megakart.data.db.CardWithDetails> =
        // Избранные — первыми: в виджете видно всего несколько карт.
        if (onlyFavorites) all.filter { it.card.favorite } else all

    private fun loadCards(context: Context): List<WidgetCard> {
        val container = runCatching { (context.applicationContext as MegaKartApp).container }
            .getOrNull() ?: return emptyList()
        return runCatching {
            val all = runBlocking { container.cardRepository.cards.first() }
            val list = filterCards(all)
            list.sortedByDescending { it.card.favorite }.map { item ->
                // Свой макет важнее фирменного; грузим его с диска.
                // Размер небольшой: лаунчер перерисовывает плитки на каждый шаг
                // растягивания, тяжёлые битмапы там тормозят.
                val customFile = ru.bereza.megakart.util.AppFiles.resolve(
                    context,
                    item.card.customArt
                )
                val loaded = if (customFile != null) {
                    runCatching {
                        android.graphics.BitmapFactory.decodeFile(customFile.absolutePath)
                    }.getOrNull()
                } else {
                    val coverPath = item.card.artworkAsset ?: item.frontImage?.path
                    val fromCard = runCatching {
                        container.cardArtRepository.load(coverPath, 256)
                    }.getOrNull()
                    // Макета нет — подбираем по названию магазина, чтобы
                    // в виджете была фирменная обложка, а не цветной квадрат.
                    fromCard ?: runCatching {
                        val asset = runBlocking {
                            container.cardArtRepository.defaultFor(
                                item.card.storeId,
                                item.card.storeName
                            )
                        }
                        container.cardArtRepository.load(asset, 256)
                    }.getOrNull()
                }
                val software = if (loaded != null && loaded.config == android.graphics.Bitmap.Config.HARDWARE) {
                    loaded.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                } else {
                    loaded
                }
                WidgetCard(item.card.id, item.card.storeName, software, item.card.paletteId)
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        /** Текущая страница каждого виджета (лаунчер состояние не хранит). */
        internal val currentPage = mutableMapOf<Int, Int>()

        /** Минимальная ширина плитки, dp: по ней считаются ряды и колонки. */
        const val MIN_TILE_DP = 72

        /** Пропорция карты: ширина / высота. */
        const val CARD_ASPECT = 1.585f

        /** Обновляет данные во всех виджетах после изменения коллекции. */
        fun refreshAll(context: Context) {
        CardListWidgetProvider().refresh(context)
        CardGridWidgetProvider.refresh(context)
            listOf(CardWidgetProvider::class.java, FavoritesWidgetProvider::class.java)
                .forEach { provider ->
                    runCatching {
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                        if (ids.isEmpty()) return@runCatching
                        val intent = Intent(context, provider).apply {
                            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                        }
                        context.sendBroadcast(intent)
                    }
                }
        }

        const val EXTRA_PAGE = "widget_page"
        const val ACTION_PAGE = "ru.bereza.megakart.widget.PAGE"

        const val EXTRA_CARD_ID = "widget_card_id"
        const val EXTRA_OPEN_ADD = "widget_open_add"
    }
}

private sealed class WidgetSlot {
    data class Card(val card: WidgetCard) : WidgetSlot()
    data object Add : WidgetSlot()
}

/** Виджет только с избранными картами. */
class FavoritesWidgetProvider : CardWidgetProvider() {
    override val onlyFavorites: Boolean = true

    // Избранное добавляется в самом приложении, кнопка «+» в виджете лишняя.
    override val showAddTile: Boolean = false
}

/**
 * Виджет-сетка со страницами: стрелки «‹ ›» показывают следующие карты,
 * когда их больше, чем помещается в размер виджета.
 */
class PagedCardsWidgetProvider : CardWidgetProvider() {

    override val layoutRes: Int = R.layout.widget_cards_paged

    override val paged: Boolean = true

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_PAGE) {
            val widgetIds = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, PagedCardsWidgetProvider::class.java))
            val target = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            val page = intent.getIntExtra(EXTRA_PAGE, 0)
            if (target != -1) {
                currentPage[target] = page
                val manager = AppWidgetManager.getInstance(context)
                onUpdate(context, manager, intArrayOf(target))
            }
            return
        }
        super.onReceive(context, intent)
    }
}
