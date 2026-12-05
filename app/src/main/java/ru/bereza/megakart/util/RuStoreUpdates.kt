package ru.bereza.megakart.util

import android.app.Activity
import android.util.Log
import androidx.activity.ComponentActivity
import ru.rustore.sdk.appupdate.listener.InstallStateUpdateListener
import ru.rustore.sdk.appupdate.manager.RuStoreAppUpdateManager
import ru.rustore.sdk.appupdate.manager.factory.RuStoreAppUpdateManagerFactory
import ru.rustore.sdk.appupdate.model.AppUpdateInfo
import ru.rustore.sdk.appupdate.model.AppUpdateOptions
import ru.rustore.sdk.appupdate.model.AppUpdateType
import ru.rustore.sdk.appupdate.model.InstallStatus
import ru.rustore.sdk.appupdate.model.UpdateAvailability

/**
 * Обновление внутри приложения через RuStore.
 *
 * Проверяем обновление при запуске, но только если приложение установлено
 * из RuStore: в других магазинах этот SDK не найдёт версию и молча ничего
 * не сделает. Обновление гибкое — скачивается в фоне, экран установки
 * показываем, когда файл готов.
 */
class RuStoreUpdates(private val activity: ComponentActivity) {

    private val manager: RuStoreAppUpdateManager =
        RuStoreAppUpdateManagerFactory.create(activity)

    private var listening = false
    private var installShown = false

    private val listener = InstallStateUpdateListener { state ->
        when (state.installStatus) {
            InstallStatus.DOWNLOADED -> activity.runOnUiThread { installIfReady() }
            InstallStatus.FAILED -> Log.d(TAG, "не удалось скачать обновление")
            InstallStatus.DOWNLOAD_INTERRUPTED -> Log.d(TAG, "загрузка прервана")
            else -> Unit
        }
    }

    fun checkOnLaunch() {
        if (AppInstallSource.detect(activity) != AppInstallSource.RU_STORE) {
            Log.d(TAG, "установлено не из RuStore — обновление не проверяем")
            return
        }
        manager.getAppUpdateInfo()
            .addOnSuccessListener { info ->
                when (info.updateAvailability) {
                    UpdateAvailability.UPDATE_AVAILABLE -> {
                        if (info.installStatus == InstallStatus.DOWNLOADED) {
                            activity.runOnUiThread { installIfReady() }
                        } else {
                            startDownload(info)
                        }
                    }

                    UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> listen()
                    else -> Unit
                }
            }
            .addOnFailureListener { Log.d(TAG, "проверка обновления не удалась: ${it.message}") }
    }

    /** Продолжает начатое обновление при возврате в приложение. */
    fun onResume() {
        if (!listening) return
        manager.getAppUpdateInfo().addOnSuccessListener { info ->
            if (info.installStatus == InstallStatus.DOWNLOADED) installIfReady()
        }
    }

    private fun startDownload(info: AppUpdateInfo) {
        listen()
        manager.startUpdateFlow(info, AppUpdateOptions.Builder().build())
            .addOnSuccessListener { stopListening() }
            .addOnFailureListener { Log.d(TAG, "не удалось начать обновление: ${it.message}") }
    }

    private fun installIfReady() {
        if (installShown) return
        installShown = true
        stopListening()
        manager.completeUpdate(
            AppUpdateOptions.Builder().appUpdateType(AppUpdateType.FLEXIBLE).build()
        ).addOnFailureListener {
            Log.d(TAG, "экран установки не открылся: ${it.message}")
            installShown = false
        }
    }

    private fun listen() {
        if (listening) return
        manager.registerListener(listener)
        listening = true
    }

    private fun stopListening() {
        if (!listening) return
        manager.unregisterListener(listener)
        listening = false
    }

    companion object {
        private const val TAG = "RuStoreUpdates"
    }
}
