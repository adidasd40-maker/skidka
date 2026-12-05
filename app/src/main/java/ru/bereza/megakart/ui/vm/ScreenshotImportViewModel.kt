package ru.bereza.megakart.ui.vm

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.data.CardDraft
import ru.bereza.megakart.data.CodeDraft
import ru.bereza.megakart.importer.screenshots.ScannedCard
import ru.bereza.megakart.importer.screenshots.ScreenshotScanner
import java.io.File

data class ScreenshotImportState(
    val scanning: Boolean = false,
    val processed: Int = 0,
    val total: Int = 0,
    val items: List<ScannedCard> = emptyList(),
    val selected: Set<String> = emptySet(),
    val busy: Boolean = false,
    val imported: Int? = null,
    val message: String? = null
) {
    val selectedItems: List<ScannedCard>
        get() = items.filter { it.id in selected }
}

/**
 * Пакетный импорт карт со скриншотов: распознаём, показываем на проверку,
 * импортируем выбранные. Обработка идёт по одному файлу, чтобы не забивать память.
 */
class ScreenshotImportViewModel(private val container: AppContainer) : ViewModel() {

    private val scanner = ScreenshotScanner(container.context)
    private val _state = MutableStateFlow(ScreenshotImportState())
    val state: StateFlow<ScreenshotImportState> = _state.asStateFlow()

    fun scan(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    scanning = true,
                    processed = 0,
                    total = uris.size,
                    items = emptyList(),
                    selected = emptySet(),
                    imported = null,
                    message = null
                )
            }
            val stores = runCatching {
                container.catalogRepository.stores.first()
            }.getOrDefault(emptyList())

            uris.forEachIndexed { index, uri ->
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "screenshot_$index"
                val card = runCatching {
                    withContext(Dispatchers.Default) { scanner.scan(uri, name, stores) }
                }.getOrNull()
                if (card != null) {
                    _state.update { state ->
                        state.copy(
                            items = state.items + card,
                            selected = state.selected + card.id
                        )
                    }
                }
                _state.update { it.copy(processed = index + 1) }
            }
            _state.update { state ->
                state.copy(
                    scanning = false,
                    message = if (state.items.isEmpty()) "Не удалось распознать карты на выбранных скриншотах"
                    else null
                )
            }
        }
    }

    fun toggle(id: String) = _state.update { state ->
        val selected = state.selected.toMutableSet()
        if (!selected.add(id)) selected.remove(id)
        state.copy(selected = selected)
    }

    fun toggleAll() = _state.update { state ->
        val allSelected = state.items.isNotEmpty() && state.selected.size == state.items.size
        state.copy(selected = if (allSelected) emptySet() else state.items.map { it.id }.toSet())
    }

    fun rename(id: String, name: String) = _state.update { state ->
        state.copy(items = state.items.map { if (it.id == id) it.copy(storeName = name) else it })
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun import(onDone: () -> Unit) {
        val selected = _state.value.selectedItems
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            var saved = 0
            selected.forEach { item ->
                val artwork = runCatching {
                    container.cardArtRepository.defaultFor(item.storeId, item.storeName)
                }.getOrNull()
                val coverUri = if (artwork == null && item.coverPath != null) {
                    Uri.fromFile(File(item.coverPath))
                } else null
                val draft = CardDraft(
                    storeId = item.storeId,
                    storeName = item.storeName,
                    categoryId = item.categoryId,
                    artworkAsset = artwork,
                    codes = if (item.code.isNotBlank()) {
                        listOf(
                            CodeDraft(
                                format = item.format,
                                rawValue = item.code,
                                isPrimary = true
                            )
                        )
                    } else emptyList(),
                    newFrontUri = coverUri
                )
                val result = runCatching {
                    container.cardRepository.save(draft, usageBumpStoreId = item.storeId)
                }
                if (result.isSuccess) saved++
            }
            _state.update {
                it.copy(busy = false, imported = saved, message = "Импортировано карт: $saved")
            }
            onDone()
        }
    }
}
