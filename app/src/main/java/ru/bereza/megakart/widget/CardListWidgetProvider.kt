package ru.bereza.megakart.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import ru.bereza.megakart.R

/**
 * Виджет-список карт: вертикальный прокручиваемый список с обложками.
 *
 * В отличие от сетки из фиксированных ячеек, этот виджет использует
 * RemoteViewsService, поэтому карт может быть сколько угодно и они
 * прокручиваются вместе с виджетом.
 */
class CardListWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_card_list)
            val serviceIntent = Intent(context, CardListWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = android.net.Uri.parse("skidka-list://$widgetId")
            }
            views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_list_empty)

            // Шаблон интента: карта приходит из fill-in intent строки списка.
            // FLAG_MUTABLE обязателен, иначе система не подставит её данные.
            val template = Intent(context, ru.bereza.megakart.ui.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                WIDGET_TEMPLATE_REQUEST + widgetId,
                template,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_list, pending)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    /** Перечитать данные после изменения коллекции. */
    fun refresh(context: Context) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, CardListWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }
    }

    private companion object {
        const val WIDGET_TEMPLATE_REQUEST = 7300
    }
}
