package ru.bereza.megakart.ui.vm

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.backup.CloudVersion
import ru.bereza.megakart.backup.RestoreMode
import ru.bereza.megakart.backup.RestoreReport
import ru.bereza.megakart.backup.YandexOAuth

data class BackupState(
    val connected: Boolean = false,
    val login: String? = null,
    val busy: Boolean = false,
    val versions: List<CloudVersion> = emptyList(),
    val recoveryCode: String = "",
    val lastBackupAt: Long = 0L,
    val lastBytes: Long = 0L,
    val usedSpace: Long = 0L,
    val totalSpace: Long = 0L,
    val message: String? = null,
    val error: String? = null,
    val report: RestoreReport? = null,
    val autoBackup: Boolean = true,
    val wifiOnly: Boolean = false
)

class BackupViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(BackupState())
    val state: StateFlow<BackupState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            _state.update { it.copy(recoveryCode = container.backupManager.recoveryCode()) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val settings = container.settingsRepository.settings.first()
            _state.update {
                it.copy(
                    connected = container.backupManager.isCloudConnected(),
                    login = container.tokenStore.login(),
                    recoveryCode = container.backupManager.recoveryCode(),
                    lastBackupAt = settings.lastBackupAt,
                    lastBytes = settings.lastBackupBytes,
                    autoBackup = settings.autoBackupEnabled,
                    wifiOnly = settings.backupWifiOnly
                )
            }
            if (container.backupManager.isCloudConnected()) {
                loadVersions()
                loadQuota()
            }
        }
    }

    private fun loadQuota() = viewModelScope.launch {
        runCatching { container.yandexClient.checkConnection() }
            .onSuccess { info ->
                _state.update { it.copy(usedSpace = info.usedSpace, totalSpace = info.totalSpace) }
            }
    }

    fun loadVersions() = viewModelScope.launch {
        _state.update { it.copy(busy = true, error = null) }
        runCatching { container.backupManager.listVersions() }
            .onSuccess { versions -> _state.update { it.copy(versions = versions, busy = false) } }
            .onFailure { error ->
                _state.update { it.copy(busy = false, error = sessionError(error, "Не удалось получить список копий")) }
            }
    }

    fun connectWithToken(token: String) {
        if (token.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            container.tokenStore.save(token.trim(), null, null)
            val login = runCatching { YandexOAuth.fetchLogin(token.trim()) }.getOrNull()
            if (login != null) container.tokenStore.save(token.trim(), login, null)
            runCatching { container.yandexClient.checkConnection() }
                .onSuccess { info ->
                    _state.update {
                        it.copy(
                            connected = true,
                            login = login,
                            busy = false,
                            message = "Яндекс.Диск подключён",
                            usedSpace = info.usedSpace,
                            totalSpace = info.totalSpace
                        )
                    }
                    container.backupManager.scheduleAutoBackup()
                    loadVersions()
                }
                .onFailure { error ->
                    container.tokenStore.clear()
                    _state.update {
                        it.copy(
                            connected = false,
                            busy = false,
                            error = error.message ?: "Токен не принят Яндексом"
                        )
                    }
                }
        }
    }

    fun connectWithCode(code: String, clientId: String) {
        if (code.isBlank() || clientId.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching {
                YandexOAuth.exchangeCode(
                    code = code.trim(),
                    clientId = clientId,
                    redirectUri = ru.bereza.megakart.BuildConfig.YANDEX_REDIRECT_URI,
                    // client_secret не передаётся: публичный клиент, обмен по коду.
                    clientSecret = null
                )
            }
                .onSuccess { result ->
                    android.util.Log.d("YandexAuth", "token ok, expires=${result.expiresInSeconds}")
                    // Срок действия сохраняем, иначе токен «живёт» только до сбоя.
                    val saved = container.tokenStore.save(
                        result.token,
                        null,
                        System.currentTimeMillis() + result.expiresInSeconds * 1000L
                    )
                    if (!saved) {
                        _state.update {
                            it.copy(
                                busy = false,
                                error = "Не удалось сохранить токен. Попробуйте ещё раз."
                            )
                        }
                        return@launch
                    }
                    val login = runCatching { YandexOAuth.fetchLogin(result.token) }.getOrNull()
                    if (login != null) container.tokenStore.save(result.token, login, null)
                    _state.update {
                        it.copy(connected = true, login = login, busy = false, message = "Яндекс.Диск подключён")
                    }
                    loadVersions()
                    loadQuota()
                }
                .onFailure { error ->
                    android.util.Log.e("YandexAuth", "token error: ${error.message}", error)
                    _state.update {
                        it.copy(busy = false, error = error.message ?: "Не удалось обменять код на токен")
                    }
                }
        }
    }

    fun disconnect() = viewModelScope.launch {
        container.tokenStore.clear()
        _state.update {
            it.copy(connected = false, login = null, versions = emptyList(), message = "Яндекс.Диск отключён")
        }
    }

    fun backupNow() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null, message = null) }
            runCatching { container.backupManager.uploadNow() }
                .onSuccess { version ->
                    android.util.Log.d("Backup", "upload ok: ${version.cards} cards, ${version.sizeBytes} bytes")
                    container.settingsRepository.recordBackup(
                        System.currentTimeMillis(),
                        version.cards,
                        version.sizeBytes
                    )
                    _state.update {
                        it.copy(
                            busy = false,
                            message = "Копия создана: ${version.cards} карт, ${version.sizeBytes} байт",
                            lastBackupAt = System.currentTimeMillis(),
                            lastBytes = version.sizeBytes
                        )
                    }
                    loadVersions()
                }
                .onFailure { error ->
                    android.util.Log.e("Backup", "upload failed: ${error.message}", error)
                    _state.update { it.copy(busy = false, error = sessionError(error, "Не удалось создать копию")) }
                }
        }
    }

    fun restore(version: CloudVersion, code: String, mode: RestoreMode) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null, report = null) }
            runCatching {
                container.backupManager.restoreFromVersion(
                    version = version,
                    recoveryCode = code.ifBlank { container.backupManager.recoveryCode() },
                    mode = mode
                )
            }.onSuccess { report ->
                _state.update { it.copy(busy = false, report = report, message = "Восстановление завершено") }
            }.onFailure { error ->
                _state.update { it.copy(busy = false, error = error.message ?: "Восстановление не выполнено") }
            }
        }
    }

    fun deleteVersion(version: CloudVersion) = viewModelScope.launch {
        runCatching { container.backupManager.deleteVersion(version) }
            .onSuccess { loadVersions() }
            .onFailure { error -> _state.update { it.copy(error = sessionError(error, "Ошибка Яндекс.Диска")) } }
    }

    fun deleteAllCloud() = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        runCatching { container.backupManager.deleteAllCloud() }
            .onSuccess {
                _state.update { it.copy(busy = false, versions = emptyList(), message = "Копии удалены из облака") }
            }
            .onFailure { error -> _state.update { it.copy(busy = false, error = sessionError(error, "Ошибка Яндекс.Диска")) } }
    }

    fun setAutoBackup(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setAutoBackup(enabled)
        _state.update { it.copy(autoBackup = enabled) }
    }

    fun setWifiOnly(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setBackupWifiOnly(enabled)
        _state.update { it.copy(wifiOnly = enabled) }
    }

    /**
     * Понятное сообщение об ошибке. Если Яндекс отозвал доступ или токен
     * протух, сохранённый токен стирается: пользователь сразу увидит
     * «подключите заново», а не непонятный код ошибки.
     */
    private fun sessionError(error: Throwable, fallback: String): String {
        if (error is ru.bereza.megakart.backup.YandexDiskClient.ApiException &&
            (error.statusCode == 401 || error.statusCode == 403)
        ) {
            runCatching { container.tokenStore.clear() }
            _state.update { it.copy(connected = false, login = null) }
            return "Яндекс.Диск просит войти заново: доступ отозван или срок истёк"
        }
        return error.message ?: fallback
    }

    fun exportToFile(uri: Uri) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        runCatching { container.backupManager.exportTo(uri) }
            .onSuccess { bytes ->
                _state.update { it.copy(busy = false, message = "Копия сохранена: ${bytes} байт") }
            }
            .onFailure { error -> _state.update { it.copy(busy = false, error = sessionError(error, "Ошибка Яндекс.Диска")) } }
    }

    /** Открытый ZIP без шифрования: для переноса в другие приложения. */
    fun exportOpenZip(uri: Uri) = viewModelScope.launch {
        _state.update { it.copy(busy = true, error = null) }
        runCatching { container.backupManager.exportOpenTo(uri) }
            .onSuccess { bytes ->
                _state.update {
                    it.copy(busy = false, message = "Открытый ZIP сохранён: ${bytes} байт")
                }
            }
            .onFailure { error -> _state.update { it.copy(busy = false, error = sessionError(error, "Ошибка Яндекс.Диска")) } }
    }

    fun importFromFile(uri: Uri, code: String, mode: RestoreMode) = viewModelScope.launch {
        _state.update { it.copy(busy = true, error = null, report = null) }
        runCatching {
            container.backupManager.restoreFromUri(
                uri = uri,
                recoveryCode = code.ifBlank { container.backupManager.recoveryCode() },
                mode = mode
            )
        }.onSuccess { report ->
            _state.update { it.copy(busy = false, report = report, message = "Копия восстановлена") }
        }.onFailure { error ->
            _state.update { it.copy(busy = false, error = error.message ?: "Не удалось восстановить копию") }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null, error = null) }
}
