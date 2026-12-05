package ru.bereza.megakart.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.data.AppSettings
import ru.bereza.megakart.data.NearbyHit
import ru.bereza.megakart.data.SortMode
import ru.bereza.megakart.data.ViewMode
import ru.bereza.megakart.data.db.CardWithDetails

/** Состояние «умного геоопределения». */
enum class GeoStatus {
    /** Функция выключена пользователем. */
    DISABLED,
    /** Нет разрешения на геолокацию. */
    NO_PERMISSION,
    /** Позиция получена, совпадений нет. */
    IDLE,
    /** Рядом есть сохранённые магазины. */
    ACTIVE
}

data class GeoUiState(
    val status: GeoStatus = GeoStatus.IDLE,
    val nearby: List<NearbyHit> = emptyList()
)

data class MainUiState(
    val cards: List<CardWithDetails> = emptyList(),
    val allCards: List<CardWithDetails> = emptyList(),
    val favorites: List<CardWithDetails> = emptyList(),
    val query: String = "",
    val categoryFilter: String = "",
    val settings: AppSettings = AppSettings(),
    val loading: Boolean = true,
    val totalCards: Int = 0,
    val geo: GeoUiState = GeoUiState()
) {
    fun nearbyDistance(cardId: String): Double? =
        geo.nearby.firstOrNull { it.cardId == cardId }?.distanceMeters
}

/** Служебный фильтр «Избранные» в общей строке фильтров. */
const val FAVORITES_FILTER = "__favorites__"

/** Подборка «без фото»: у карты нет ни одной фотографии. */
const val NO_PHOTO_FILTER = "__no_photo__"

/** Подборка «истекают»: срок годности в ближайшие 30 дней или уже прошёл. */
const val EXPIRING_FILTER = "__expiring__"

/** Окно «скоро истекает» — 30 дней. */
const val EXPIRING_WINDOW_MS = 30L * 24 * 60 * 60 * 1000

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val query = MutableStateFlow("")
    private val category = MutableStateFlow("")
    private val geo = MutableStateFlow(GeoUiState())

    init {
        viewModelScope.launch {
            container.filterRequest.collect { requested ->
                if (requested != null) {
                    category.value = requested
                    container.filterRequest.value = null
                }
            }
        }
        refreshLocation()
    }

    /**
     * Точечная проверка геопозиции: только по действию пользователя
     * (открытие экрана или ручное обновление), без фонового отслеживания.
     */
    fun refreshLocation() = viewModelScope.launch {
        val settings = container.settingsRepository.settings.first()
        if (!settings.geoEnabled) {
            geo.value = GeoUiState(status = GeoStatus.DISABLED)
            return@launch
        }
        if (!container.locationHelper.hasPermission()) {
            geo.value = GeoUiState(status = GeoStatus.NO_PERMISSION)
            return@launch
        }
        val current = container.locationHelper.currentLocation(3_500)
        if (current == null) {
            geo.value = GeoUiState(status = GeoStatus.IDLE)
            return@launch
        }
        val points = container.geoRepository.all()
        val hits = container.geoRepository.nearby(points, current)
        geo.value = GeoUiState(
            status = if (hits.isEmpty()) GeoStatus.IDLE else GeoStatus.ACTIVE,
            nearby = hits
        )
    }

    val state: StateFlow<MainUiState> = combine(
        container.cardRepository.cards,
        query,
        category,
        container.settingsRepository.settings,
        geo
    ) { cards, queryText, categoryId, settings, geoState ->
        val visible = cards.filter { details ->
            val card = details.card
            val matchesCategory = when (categoryId) {
                "" -> true
                FAVORITES_FILTER -> card.favorite
                NO_PHOTO_FILTER -> details.images.isEmpty()
                EXPIRING_FILTER -> {
                    val expires = card.expiresAt
                    expires != null && expires <= System.currentTimeMillis() + EXPIRING_WINDOW_MS
                }

                else -> card.categoryId == categoryId
            }
            val text = queryText.trim()
            val matchesQuery = text.isEmpty() || run {
                val lower = text.lowercase()
                card.storeName.lowercase().contains(lower) ||
                    card.title.lowercase().contains(lower) ||
                    (settings.searchNotes && card.notes.lowercase().contains(lower)) ||
                    details.barcodes.any { it.rawValue.contains(text) }
            }
            matchesCategory && matchesQuery
        }
        val baseSorted = when (settings.sortMode) {
            SortMode.CUSTOM -> visible.sortedWith(
                compareBy<CardWithDetails> { it.card.favorite.not() }
                    .thenBy { it.card.sortOrder }
                    .thenByDescending { it.card.updatedAt }
            )
            SortMode.NAME -> visible.sortedBy { it.card.storeName.lowercase() }
            SortMode.ADDED -> visible.sortedByDescending { it.card.createdAt }
            SortMode.LAST_USED -> visible.sortedByDescending { it.card.lastUsedAt }
        }
        // Оставляем только точки реально существующих карт: после удаления карты
        // её геоточка могла остаться и попадала в блок «Рядом с вами».
        val cardIds = cards.map { it.card.id }.toSet()
        val nearby = geoState.nearby.filter { it.cardId in cardIds }
        val geoFiltered = geoState.copy(nearby = nearby)
        // Карты, рядом с которыми находится пользователь, поднимаются наверх.
        val nearbyIds = nearby.map { it.cardId }.toSet()
        val sorted = baseSorted.sortedBy { if (it.card.id in nearbyIds) 0 else 1 }

        MainUiState(
            cards = sorted,
            allCards = cards,
            favorites = cards.filter { it.card.favorite },
            query = queryText,
            categoryFilter = categoryId,
            settings = settings,
            loading = false,
            totalCards = cards.size,
            geo = geoFiltered
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setCategory(value: String) {
        category.value = value
    }

    fun setViewMode(mode: ViewMode) = viewModelScope.launch {
        container.settingsRepository.setViewMode(mode)
    }

    fun setSortMode(mode: SortMode) = viewModelScope.launch {
        container.settingsRepository.setSortMode(mode)
    }

    /** Двигает карту на одну позицию вверх (-1) или вниз (+1) в ручном порядке. */
    fun moveCard(cardId: String, direction: Int) = viewModelScope.launch {
        val current = state.value.cards.map { it.card.id }.toMutableList()
        val index = current.indexOf(cardId)
        if (index < 0) return@launch
        val target = index + direction
        if (target !in current.indices) return@launch
        val moved = current.removeAt(index)
        current.add(target, moved)
        // Ручной порядок — переключаем режим сортировки и сохраняем последовательность.
        container.settingsRepository.setSortMode(SortMode.CUSTOM)
        container.cardRepository.reorder(current)
    }
    fun delete(cardId: String) = viewModelScope.launch {
        container.geoRepository.deleteForCard(cardId)
        container.cardRepository.delete(cardId)
    }

    fun toggleFavorite(card: CardWithDetails) = viewModelScope.launch {
        container.cardRepository.toggleFavorite(card.card.id, !card.card.favorite)
    }

    fun markUsed(cardId: String) = viewModelScope.launch {
        container.cardRepository.markUsed(cardId)
    }
}
