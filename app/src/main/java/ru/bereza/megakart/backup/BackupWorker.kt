package ru.bereza.megakart.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.bereza.megakart.MegaKartApp

/**
 * Фоновое резервное копирование: объединяет частые изменения в одну операцию,
 * повторяет попытку при ошибке сети и не удаляет предыдущую успешную копию,
 * пока новая не загружена и не проверена.
 */
class BackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? MegaKartApp ?: return@withContext Result.failure()
        val container = app.container
        val manager = container.backupManager

        val settings = container.settingsRepository.settings.first()
        if (!settings.autoBackupEnabled || !manager.isCloudConnected()) {
            return@withContext Result.success()
        }

        val lastChange = container.database.syncDao().lastUpdated() ?: 0L
        if (settings.lastBackupAt > 0 && lastChange <= settings.lastBackupAt) {
            return@withContext Result.success()
        }

        runCatching {
            val version = manager.uploadNow()
            val cards = container.database.cardDao().count()
            container.settingsRepository.recordBackup(
                System.currentTimeMillis(),
                cards,
                version.sizeBytes
            )
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { if (runAttemptCount < 5) Result.retry() else Result.failure() }
        )
    }
}
