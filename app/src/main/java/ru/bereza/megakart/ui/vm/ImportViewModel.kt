package ru.bereza.megakart.ui.vm

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.importer.ImportAnalysis
import ru.bereza.megakart.importer.ImportOutcome
import ru.bereza.megakart.importer.StocardImporter

enum class ImportStage { IDLE, ANALYZING, PASSWORD_REQUIRED, PREVIEW, IMPORTING, DONE, ERROR }

data class ImportState(
    val stage: ImportStage = ImportStage.IDLE,
    val analysis: ImportAnalysis? = null,
    val selected: Set<String> = emptySet(),
    val error: String? = null,
    val passwordError: String? = null,
    val outcome: ImportOutcome? = null,
    val importedCards: Int = 0
)

class ImportViewModel(private val container: AppContainer) : ViewModel() {

    private val importer = StocardImporter(container.context)
    private val _state = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = _state.asStateFlow()

    private var pendingUri: Uri? = null

    fun selectFile(uri: Uri) {
        pendingUri = uri
        analyze(uri, null)
    }

    fun submitPassword(password: String) {
        val uri = pendingUri ?: return
        analyze(uri, password)
    }

    private fun analyze(uri: Uri, password: String?) {
        _state.update {
            it.copy(stage = ImportStage.ANALYZING, error = null, passwordError = null)
        }
        viewModelScope.launch {
            runCatching { importer.analyze(uri, password) }
                .onSuccess { analysis ->
                    _state.update {
                        it.copy(
                            stage = ImportStage.PREVIEW,
                            analysis = analysis,
                            selected = analysis.candidates.map { c -> c.tempId }.toSet()
                        )
                    }
                }
                .onFailure { error ->
                    if (error is StocardImporter.PasswordRequiredException) {
                        _state.update {
                            it.copy(
                                stage = ImportStage.PASSWORD_REQUIRED,
                                passwordError = null,
                                error = null
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(
                                stage = if (password == null) ImportStage.ERROR else ImportStage.PASSWORD_REQUIRED,
                                error = error.message ?: "Не удалось прочитать архив",
                                passwordError = if (password != null) error.message else null
                            )
                        }
                    }
                }
        }
    }

    fun toggle(id: String) = _state.update { current ->
        val selected = current.selected.toMutableSet()
        if (!selected.add(id)) selected.remove(id)
        current.copy(selected = selected)
    }

    fun toggleAll() = _state.update { current ->
        val all = current.analysis?.candidates?.map { it.tempId }?.toSet() ?: emptySet()
        current.copy(selected = if (current.selected.size == all.size) emptySet() else all)
    }

    fun runImport() {
        val analysis = _state.value.analysis ?: return
        val selected = _state.value.selected
        if (selected.isEmpty()) return
        _state.update { it.copy(stage = ImportStage.IMPORTING) }
        viewModelScope.launch {
            runCatching {
                val cards = importer.toImportedCards(analysis, selected).map { card ->
                    // Фирменный макет подбирается по названию магазина.
                    card.copy(
                        artworkAsset = container.cardArtRepository.defaultFor(null, card.storeName)
                    )
                }
                val existing = container.database.cardDao().getAllOnce()
                    .mapNotNull { it.primaryBarcode?.let { b -> "${b.format}|${b.rawValue}" } }
                    .toHashSet()
                val filtered = cards.filter { card ->
                    val code = card.codes.firstOrNull()
                    code == null || !existing.contains("${code.format}|${code.rawValue}")
                }
                val inserted = container.cardRepository.importCards(filtered)
                ImportOutcome(
                    imported = inserted,
                    skipped = cards.size - inserted,
                    images = filtered.sumOf { it.imageBytes.size },
                    warnings = analysis.warnings
                )
            }.onSuccess { outcome ->
                _state.update {
                    it.copy(
                        stage = ImportStage.DONE,
                        outcome = outcome,
                        importedCards = outcome.imported
                    )
                }
                container.backupManager.scheduleAutoBackup()
            }.onFailure { error ->
                _state.update {
                    it.copy(stage = ImportStage.ERROR, error = error.message ?: "Импорт не выполнен")
                }
            }
        }
    }

    fun reset() {
        _state.value = ImportState()
        pendingUri = null
    }
}
