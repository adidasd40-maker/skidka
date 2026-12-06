package ru.bereza.megakart.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import ru.bereza.megakart.MegaKartApp
import ru.bereza.megakart.R
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.ui.theme.paletteFor
import ru.bereza.megakart.util.AppFiles

/** Сервис списка: отдаёт адаптер виджета. */
class CardListWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        CardListFactory(applicationContext)
}

/** Фабрика строк виджета: карта, обложка, хвост номера. */
class CardListFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private data class Row(
        val id: String,
        val name: String,
        val number: String,
        val cover: Bitmap?,
        val paletteId: String
    )

    private var rows: List<Row> = emptyList()

    override fun onCreate() = load()

    override fun onDataSetChanged() = load()

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val row = rows.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_card_row)
        val views = RemoteViews(context.packageName, R.layout.widget_card_row)
        views.setTextViewText(R.id.widget_row_name, row.name)
        views.setTextViewText(R.id.widget_row_number, row.number)
        if (row.cover != null) {
            views.setImageViewBitmap(R.id.widget_row_cover, row.cover)
            views.setViewVisibility(R.id.widget_row_cover, View.VISIBLE)
            views.setViewVisibility(R.id.widget_row_dot, View.GONE)
        } else {
            views.setImageViewBitmap(R.id.widget_row_cover, null)
            views.setViewVisibility(R.id.widget_row_dot, View.VISIBLE)
            views.setInt(
                R.id.widget_row_dot,
                "setBackgroundColor",
                paletteFor(row.paletteId).start.value.toInt()
            )
            views.setViewVisibility(R.id.widget_row_cover, View.GONE)
        }
        val fillIn = Intent().apply {
            putExtra(CardWidgetProvider.EXTRA_CARD_ID, row.id)
        }
        views.setOnClickFillInIntent(R.id.widget_row_root, fillIn)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = rows.getOrNull(position)?.id?.hashCode()?.toLong() ?: 0L

    override fun hasStableIds(): Boolean = true

    private fun load() {
        val app = context.applicationContext as? MegaKartApp ?: return
        // Тот же источник и порядок, что у сетки: избранные, недавние, ручной порядок.
        rows = CardWidgetData.load(context).map { card ->
            Row(
                id = card.id,
                name = card.name,
                number = numberFor(app, card.id),
                cover = card.cover,
                paletteId = card.paletteId
            )
        }
    }

    private fun CardWithDetails.toRow(): Row {
        val barcode = primaryBarcode
        val number = barcode?.rawValue?.let { value ->
            if (value.length <= 4) value else "•••• " + value.takeLast(4)
        } ?: "Нет кода"
        val cover = loadCover()
        return Row(
            id = card.id,
            name = card.storeName,
            number = number,
            cover = cover,
            paletteId = card.paletteId
        )
    }

    private fun CardWithDetails.loadCover(): Bitmap? {
        val path = card.customArt ?: frontImage?.path ?: card.logoPath
        if (path != null) {
            val file = AppFiles.resolve(context, path)
            if (file != null) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                    ?.let { return it }
            }
        }
        // Обложки берём из нашей библиотеки: свой макет, затем выбранный,
        // затем подбор по названию магазина — как в виджете-сетке.
        val container = (context.applicationContext as? MegaKartApp)?.container ?: return null
        val direct = card.artworkAsset?.let { asset ->
            runCatching { container.cardArtRepository.load(asset, 256) }.getOrNull()
        }
        if (direct != null) return direct
        val suggested = runCatching {
            kotlinx.coroutines.runBlocking {
                container.cardArtRepository.defaultFor(card.storeId, card.storeName)
            }
        }.getOrNull()
        return runCatching { container.cardArtRepository.load(suggested, 256) }.getOrNull()
    }

    /** Хвост номера для строки списка. */
    private fun numberFor(app: ru.bereza.megakart.MegaKartApp, cardId: String): String {
        val details = runCatching {
            kotlinx.coroutines.runBlocking { app.container.database.cardDao().getById(cardId) }
        }.getOrNull() ?: return "Нет кода"
        val value = details.primaryBarcode?.rawValue ?: return "Нет кода"
        return if (value.length <= 4) value else "•••• " + value.takeLast(4)
    }
}
