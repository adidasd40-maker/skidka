package ru.bereza.megakart.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import ru.bereza.megakart.R

/** Сервис коллекции сеточного виджета. */
class CardGridWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        CardGridFactory(applicationContext)
}

/**
 * Фабрика плиток сетки. Данные берёт из общего [CardWidgetData], поэтому
 * обложки, палитры и порядок карт совпадают со списком и избранным.
 */
class CardGridFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var cards: List<WidgetCardData> = emptyList()

    override fun onCreate() = load()

    override fun onDataSetChanged() = load()

    override fun onDestroy() {
        cards = emptyList()
    }

    override fun getCount(): Int = cards.size

    override fun getViewAt(position: Int): RemoteViews {
        val card = cards.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_card_grid_item)
        return CardGridWidgetProvider.buildItem(context, card)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        cards.getOrNull(position)?.id?.hashCode()?.toLong() ?: 0L

    override fun hasStableIds(): Boolean = true

    private fun load() {
        cards = CardWidgetData.load(context)
    }
}
