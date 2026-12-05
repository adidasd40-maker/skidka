package ru.bereza.megakart.util

import android.content.Context
import android.os.Build

/**
 * Откуда установлено приложение. Нужно, чтобы показывать обновление и отзыв
 * в том магазине, из которого человек пришёл.
 */
enum class AppInstallSource {
    GOOGLE_PLAY,
    RU_STORE,
    OTHER,
    ;

    companion object {
        private const val INSTALLER_GOOGLE_PLAY = "com.android.vending"
        private const val INSTALLER_RU_STORE = "ru.vk.store"
        private const val INSTALLER_RU_STORE_LEGACY = "ru.store"

        fun detect(context: Context): AppInstallSource {
            val installer = installerOf(context) ?: return OTHER
            return when (installer) {
                INSTALLER_GOOGLE_PLAY -> GOOGLE_PLAY
                INSTALLER_RU_STORE, INSTALLER_RU_STORE_LEGACY -> RU_STORE
                else -> OTHER
            }
        }

        private fun installerOf(context: Context): String? {
            val manager = context.packageManager
            val packageName = context.packageName
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    manager.getInstallSourceInfo(packageName).installingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    manager.getInstallerPackageName(packageName)
                }
            }.getOrNull()
        }
    }
}
