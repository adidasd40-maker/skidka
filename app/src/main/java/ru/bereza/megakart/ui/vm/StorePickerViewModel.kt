package ru.bereza.megakart.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.data.CatalogRepository
import ru.bereza.megakart.data.db.StoreEntity

data class StorePickerState(
    val query: String = "",
    val stores: List<StoreEntity> = emptyList(),
    val popular: List<StoreEntity> = emptyList(),
    val loading: Boolean = true
)

class StorePickerViewModel(private val container: AppContainer) : ViewModel() {

    private val query = MutableStateFlow("")

    val state: StateFlow<StorePickerState> = combine(
        container.catalogRepository.stores,
        query
    ) { stores, text ->
        val normalized = CatalogRepository.normalize(text)
        val filtered = if (normalized.isBlank()) stores else stores.filter {
            it.normalizedName.contains(normalized) ||
                CatalogRepository.normalize(it.aliases).contains(normalized)
        }
        StorePickerState(
            query = text,
            stores = filtered.sortedWith(
                compareByDescending<StoreEntity> { it.usageCount }
                    .thenBy { it.name.lowercase() }
            ),
            popular = stores.filter { it.popular }.sortedByDescending { it.usageCount }.take(8),
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StorePickerState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun createCustom(name: String, categoryId: String, onCreated: (StoreEntity) -> Unit) =
        viewModelScope.launch {
            val store = container.catalogRepository.createCustom(name, categoryId, "violet")
            onCreated(store)
        }
}
