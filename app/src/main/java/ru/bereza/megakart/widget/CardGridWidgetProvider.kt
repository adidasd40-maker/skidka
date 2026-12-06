package ru.bereza.megakart.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import ru.bereza.megakart.R
import ru.bereza.megakart.ui.MainActivity
import ru.bereza.megakart.ui.theme.paletteFor

/**
 * Прокручиваемый сеточный виджет на GridView.
 *
 * Коллекция отдаётся через [CardGridWidgetService], поэтому карт может быть
 * сколько угодно — лимита в 25 ячеек, как в статичной сетке, здесь нет.
 * Плитки не растягиваются: ширину задаёт `columnWidth` в разметке, а число
 * столбцов подбирает сам GridView под размер виджета.
 */
class CardGridWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { draw(context, appWidgetManager, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        // При изменении размера столбцы пересчитываются автоматически,
        // но данные перечитываем, чтобы плитки совпали с новой шириной.
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_grid)
        draw(context, appWidgetManager, appWidgetId)
    }

    private fun draw(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_card_grid)

        val serviceIntent = Intent(context, CardGridWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            // Уникальный data даёт отдельный адаптер каждому экземпляру виджета.
            data = Uri.parse("skidka-grid://$widgetId")
        }
        views.setRemoteAdapter(R.id.widget_grid, serviceIntent)
        views.setEmptyView(R.id.widget_grid, R.id.widget_grid_empty)

        // Шаблон, с которым система объединит fill-in intent строки.
        val template = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        views.setPendingIntentTemplate(
            R.id.widget_grid,
            PendingIntent.getActivity(
                context,
                REQUEST_TEMPLATE + widgetId,
                template,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        )

        manager.updateAppWidget(widgetId, views)
    }

    companion object {

        private const val REQUEST_TEMPLATE = 8400

        /** Перечитать данные коллекции во всех экземплярах сетки. */
        fun refresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, CardGridWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_grid)
            }
        }

        /** Собирает плитку: обложка либо цветной фон с названием. */
        fun buildItem(context: Context, card: WidgetCardData): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_card_grid_item)
            if (card.cover != null) {
                views.setImageViewBitmap(R.id.widget_grid_item_image, card.cover)
                views.setViewVisibility(R.id.widget_grid_item_image, View.VISIBLE)
                views.setViewVisibility(R.id.widget_grid_item_name, View.GONE)
            } else {
                // Пустой ImageView не должен перекрывать цвет фона.
                views.setImageViewBitmap(R.id.widget_grid_item_image, null)
                views.setViewVisibility(R.id.widget_grid_item_image, View.GONE)
                views.setInt(
                    R.id.widget_grid_item_root,
                    "setBackgroundColor",
                    paletteFor(card.paletteId).start.value.toInt()
                )
                views.setTextViewText(
                    R.id.widget_grid_item_name,
                    card.name.ifBlank { "Карта" }
                )
                views.setViewVisibility(R.id.widget_grid_item_name, View.VISIBLE)
            }
            val fillIn = Intent().apply {
                putExtra(CardWidgetProvider.EXTRA_CARD_ID, card.id)
            }
            views.setOnClickFillInIntent(R.id.widget_grid_item_root, fillIn)
            return views
        }
    }
}
