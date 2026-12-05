package ru.bereza.megakart.util

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import ru.bereza.megakart.ui.MainActivity
import ru.bereza.megakart.data.db.CardWithDetails

/**
 * Ярлыки на карты: долгое нажатие на иконку приложения → конкретная карта.
 *
 * Показываем не больше пяти: у избранных приоритет, состав обновляется
 * при каждом изменении коллекции.
 */
object CardShortcuts {

    private const val MAX_SHORTCUTS = 5

    fun publish(context: Context, cards: List<CardWithDetails>) {
        val ordered = cards
            .sortedWith(
                compareByDescending<CardWithDetails> { it.card.favorite }
                    .thenBy { it.card.sortOrder }
            )
            .take(MAX_SHORTCUTS)

        val shortcuts = ordered.mapNotNull { item ->
            runCatching {
                ShortcutInfoCompat.Builder(context, "card_${item.card.id}")
                    .setShortLabel(item.card.storeName.take(12))
                    .setLongLabel(item.card.storeName)
                    .setIcon(
                        IconCompat.createWithResource(
                            context,
                            ru.bereza.megakart.R.mipmap.ic_launcher
                        )
                    )
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            putExtra(
                                ru.bereza.megakart.widget.CardWidgetProvider.EXTRA_CARD_ID,
                                item.card.id
                            )
                        }
                    )
                    .build()
            }.getOrNull()
        }

        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }
}
