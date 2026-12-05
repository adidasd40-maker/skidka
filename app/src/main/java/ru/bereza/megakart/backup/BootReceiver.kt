package ru.bereza.megakart.backup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ru.bereza.megakart.MegaKartApp

/** После перезагрузки устройства возвращает отложенное резервное копирование в очередь. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? MegaKartApp ?: return
        runCatching { app.container.backupManager.schedulePeriodicBackup() }
    }
}
