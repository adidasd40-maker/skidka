package ru.bereza.megakart.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Смена иконки приложения через activity-alias.
 *
 * Восемь псевдонимов: четыре рисунка (карты, код, кошелёк, сердце) в двух
 * вариантах — светлом и тёмном. Вариант выбирается вручную и не зависит
 * от темы системы. Если сохранённый вариант больше не существует, применяется
 * «карты» — так удаление иконки не оставляет пользователя без иконки вовсе.
 *
 * Имена компонентов вычисляются из манифеста: packageName приложения
 * (ru.bereza.skidka) и namespace (ru.bereza.megakart) не совпадают,
 * поэтому псевдонимы ищем по суффиксу, а не собираем строку вручную.
 */
object IconSwitcher {

    const val CARDS = "cards"
    const val CARDS_DARK = "cards_dark"
    const val BARCODE = "barcode"
    const val BARCODE_DARK = "barcode_dark"
    const val WALLET = "wallet"
    const val WALLET_DARK = "wallet_dark"
    const val HEART = "heart"
    const val HEART_DARK = "heart_dark"

    val variants = listOf(
        CARDS, BARCODE, WALLET, HEART,
        CARDS_DARK, BARCODE_DARK, WALLET_DARK, HEART_DARK
    )

    private fun suffixFor(variant: String): String = when (variant) {
        CARDS -> "IconCardsLight"
        CARDS_DARK -> "IconCardsDark"
        BARCODE -> "IconBarcodeLight"
        BARCODE_DARK -> "IconBarcodeDark"
        WALLET -> "IconWalletLight"
        WALLET_DARK -> "IconWalletDark"
        HEART -> "IconHeartLight"
        HEART_DARK -> "IconHeartDark"
        else -> "IconCardsLight"
    }

    /** Все объявленные псевдонимы вида *.IconCardsLight у текущего пакета. */
    private fun aliases(context: Context): Map<String, String> {
        val manager = context.packageManager
        val info = runCatching {
            manager.getPackageInfo(
                context.packageName,
                PackageManager.GET_ACTIVITIES or PackageManager.GET_DISABLED_COMPONENTS
            )
        }.getOrNull() ?: return emptyMap()

        val result = mutableMapOf<String, String>()
        info.activities?.forEach { activity ->
            val name = activity.name ?: return@forEach
            variants.forEach { variant ->
                if (name.endsWith(suffixFor(variant))) {
                    result[variant] = name
                }
            }
        }
        return result
    }

    /**
     * Страховка: если ни один псевдоним не включён, ярлык на рабочем столе
     * становится «мёртвым» и система показывает вместо запуска «О приложении».
     * В этом случае принудительно включаем целевой.
     */
    private fun ensureAnyEnabled(context: Context, map: Map<String, String>, target: String) {
        val manager = context.packageManager
        val anyEnabled = map.values.any { className ->
            manager.getComponentEnabledSetting(ComponentName(context.packageName, className)) !=
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        if (anyEnabled) return
        map[target]?.let { className ->
            runCatching {
                manager.setComponentEnabledSetting(
                    ComponentName(context.packageName, className),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    fun apply(context: Context, variant: String) {
        val manager = context.packageManager
        val target = variant.takeIf { it in variants } ?: CARDS
        val map = aliases(context)
        if (map.isEmpty()) return

        fun setState(className: String, enabled: Boolean) {
            runCatching {
                manager.setComponentEnabledSetting(
                    ComponentName(context.packageName, className),
                    if (enabled) {
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    } else {
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    },
                    PackageManager.DONT_KILL_APP
                )
            }
        }

        // Сначала включаем нужный псевдоним, только потом выключаем остальные:
        // если процесс умрёт посередине, иконка не исчезнет с рабочего стола.
        map[target]?.let { setState(it, true) }
        map.filterKeys { it != target }.values.forEach { setState(it, false) }
        ensureAnyEnabled(context, map, target)
    }
}
