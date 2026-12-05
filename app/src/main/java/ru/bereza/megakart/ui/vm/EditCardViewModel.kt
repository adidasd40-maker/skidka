package ru.bereza.megakart.ui.vm

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.barcode.BarcodeFormats
import ru.bereza.megakart.data.CardArt
import ru.bereza.megakart.data.CardDraft
import ru.bereza.megakart.data.CodeDraft
import ru.bereza.megakart.data.SavedPoint
import ru.bereza.megakart.util.GeoPoint
import ru.bereza.megakart.data.db.StoreEntity

data class EditState(
    val loading: Boolean = true,
    val cardId: String? = null,
    val storeId: String? = null,
    val storeName: String = "",
    val title: String = "",
    val categoryId: String = "other",
    val paletteId: String = "violet",
    val artworkAsset: String? = null,
    /** Макет, который пользователь убрал долгим нажатием: обратно не подставляем. */
    val removedArtwork: Set<String> = emptySet(),
    /** Макеты, выбранные вручную из библиотеки: показываем их рядом с фирменным. */
    val pickedArtworks: List<String> = emptyList(),
    val notes: String = "",
    val favorite: Boolean = false,
    val giftCard: Boolean = false,
    val balance: String = "",
    val currency: String = "RUB",
    val expiresAt: Long? = null,
    val codes: List<CodeDraft> = emptyList(),
    val frontPath: String? = null,
    /** Свой макет из галереи. */
    val customArt: String? = null,
    val newArtworkUri: Uri? = null,
    /** Свой макет после кадрирования. */
    val customArtBitmap: android.graphics.Bitmap? = null,
    val clearArtwork: Boolean = false,
    val backPath: String? = null,
    val newFrontUri: Uri? = null,
    val newBackUri: Uri? = null,
    val removeFront: Boolean = false,
    val removeBack: Boolean = false,
    val duplicateStore: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    /** Точки, добавленные до сохранения карты: попадут в базу вместе с картой. */
    val pendingPoints: List<SavedPoint> = emptyList(),
    val message: String? = null
) {
    val canSave: Boolean
        get() = !saving && (storeName.isNotBlank() || title.isNotBlank())

    val codeWarning: String?
        get() = codes.firstOrNull()?.let { BarcodeFormats.validate(it.format, it.rawValue) }

    val hasInvalidCode: Boolean
        get() = codes.any { BarcodeFormats.validate(it.format, it.rawValue) != null }
}

class EditCardViewModel(
    private val container: AppContainer,
    private val cardId: String?,
    private val initialStoreId: String?,
    initialValue: String?,
    initialFormat: String?
) : ViewModel() {

    private val _state = MutableStateFlow(EditState(loading = cardId != null))
    val state: StateFlow<EditState> = _state.asStateFlow()

    private val _locations = MutableStateFlow<List<SavedPoint>>(emptyList())

    /** Точки карты: живой поток, чтобы новый адрес появлялся сразу после сохранения. */
    val locations: StateFlow<List<SavedPoint>> = if (cardId != null) {
        container.geoRepository.observeForCard(cardId)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        _locations.asStateFlow()
    }

    private val storeNameFlow = MutableStateFlow("")

    /** Макеты карт, подходящие текущему магазину. */
    val artworks: StateFlow<List<CardArt>> = storeNameFlow
        .mapLatest { name ->
            if (name.isBlank()) emptyList()
            else container.cardArtRepository.forStore(null, name)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Полная библиотека макетов для ручного выбора. */
    val allArtworks: StateFlow<List<CardArt>> = flow {
        emit(container.cardArtRepository.all())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (cardId != null) {
            viewModelScope.launch { load(cardId) }
        } else {
            viewModelScope.launch {
                var store: StoreEntity? = null
                if (initialStoreId != null) {
                    store = container.catalogRepository.findById(initialStoreId)
                }
                _state.update {
                    it.copy(
                        loading = false,
                        storeId = store?.id,
                        storeName = store?.name.orEmpty(),
                        categoryId = store?.categoryId ?: it.categoryId,
                        paletteId = store?.paletteId ?: it.paletteId,
                        artworkAsset = store?.let { s -> container.cardArtRepository.defaultFor(s.id, s.name) }
                            ?: it.artworkAsset,
                        codes = if (!initialValue.isNullOrBlank()) {
                            listOf(
                                CodeDraft(
                                    format = initialFormat ?: BarcodeFormats.info(store?.cardTypeHint).id,
                                    rawValue = initialValue,
                                    isPrimary = true
                                )
                            )
                        } else {
                            listOf(CodeDraft(format = "CODE_128", rawValue = "", isPrimary = true))
                        }
                    )
                }
                storeNameFlow.value = store?.name.orEmpty()
            }
        }
    }

    private suspend fun load(id: String) {
        val details = container.cardRepository.getCard(id)
        if (details == null) {
            _state.update { it.copy(loading = false, message = "Карта не найдена") }
            return
        }
        _state.update {
            it.copy(
                loading = false,
                cardId = details.card.id,
                storeId = details.card.storeId,
                storeName = details.card.storeName,
                title = details.card.title,
                categoryId = details.card.categoryId,
                paletteId = details.card.paletteId,
                artworkAsset = details.card.artworkAsset,
                notes = details.card.notes,
                favorite = details.card.favorite,
                giftCard = details.card.giftCard,
                balance = details.card.balance.orEmpty(),
                currency = details.card.currency ?: "RUB",
                expiresAt = details.card.expiresAt,
                codes = details.barcodes.map { barcode ->
                    CodeDraft(
                        id = barcode.id,
                        format = barcode.format,
                        rawValue = barcode.rawValue,
                        label = barcode.label,
                        displayValue = barcode.displayValue,
                        isPrimary = barcode.isPrimary
                    )
                }.ifEmpty {
                    listOf(CodeDraft(format = "CODE_128", rawValue = "", isPrimary = true))
                },
                frontPath = details.frontImage?.path,
        customArt = details.card.customArt,
                backPath = details.backImage?.path
            )
        }
        storeNameFlow.value = details.card.storeName
    }

    fun applyStore(store: StoreEntity) = viewModelScope.launch {
        val artwork = container.cardArtRepository.defaultFor(store.id, store.name)
        _state.update {
            it.copy(
                storeId = store.id,
                storeName = store.name,
                categoryId = store.categoryId,
                paletteId = store.paletteId,
                artworkAsset = artwork ?: it.artworkAsset,
                codes = it.codes.mapIndexed { index, code ->
                    if (index == 0 && store.cardTypeHint.isNotBlank()) {
                        code.copy(format = BarcodeFormats.info(store.cardTypeHint).id)
                    } else code
                }
            )
        }
        storeNameFlow.value = store.name
        checkDuplicate()
    }

    fun setStoreName(value: String) = viewModelScope.launch {
        _state.update { it.copy(storeName = value, storeId = null) }
        storeNameFlow.value = value
        checkDuplicate()
    }

    /** Добавляет макет, выбранный в библиотеке, и делает его основным. */
    fun pickArtwork(assetPath: String) = _state.update { state ->
        // Явный выбор снимает прошлое удаление: макет возвращается в ленту.
        val picked = (state.pickedArtworks + assetPath).distinct()
        state.copy(
            pickedArtworks = picked,
            removedArtwork = state.removedArtwork - assetPath,
            artworkAsset = assetPath,
            customArtBitmap = null,
            clearArtwork = true
        )
    }

    /** Возврат к ранее сохранённому своему фото как основному оформлению. */
    fun useSavedCustomArt() = _state.update {
        it.copy(artworkAsset = null, clearArtwork = false, customArtBitmap = null)
    }

    /** Удаляет конкретный макет из оформления карты. */
    fun removeArtwork(assetPath: String) = _state.update {
        it.copy(
            removedArtwork = it.removedArtwork + assetPath,
            artworkAsset = if (it.artworkAsset == assetPath) null else it.artworkAsset,
            clearArtwork = true
        )
    }

    fun setArtwork(assetPath: String?) = _state.update {
        // Пользователь выбрал готовый макет — свой снимок больше не главный.
        it.copy(artworkAsset = assetPath, customArtBitmap = null, clearArtwork = true)
    }

    /** Подбирает фирменный макет по названию магазина. */
    fun useSuggestedArtwork() = viewModelScope.launch {
        val current = _state.value
        val suggestion = container.cardArtRepository.defaultFor(current.storeId, current.storeName)
        if (suggestion != null) {
            // Явное нажатие: макет ставим и снимаем прежние запреты.
            _state.update {
                it.copy(
                    artworkAsset = suggestion,
                    removedArtwork = emptySet(),
                    clearArtwork = false
                )
            }
        } else {
            _state.update { it.copy(message = "Для этого магазина макет не найден — выберите вручную") }
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value) }

    fun setNotes(value: String) = _state.update { it.copy(notes = value) }

    fun setCategory(value: String) = _state.update { it.copy(categoryId = value) }

    /**
     * Выбор цвета. Меняет только запасную палитру и НЕ трогает макет:
     * цвет — страховка на случай, когда макета нет. Снять макет можно
     * только явно кнопкой «Убрать макет».
     */
    fun setPalette(value: String) = _state.update {
        it.copy(paletteId = value)
    }

    fun setFavorite(value: Boolean) = _state.update { it.copy(favorite = value) }

    fun setGiftCard(value: Boolean) = _state.update { it.copy(giftCard = value) }

    fun setBalance(value: String) = _state.update { it.copy(balance = value) }

    fun setCurrency(value: String) = _state.update { it.copy(currency = value) }

    fun setExpiry(value: Long?) = _state.update { it.copy(expiresAt = value) }

    fun addCode(format: String, value: String, label: String? = null) = viewModelScope.launch {
        _state.update { current ->
            val exists = current.codes.any { it.format == format && it.rawValue == value }
            if (exists) current else current.copy(
                codes = current.codes + CodeDraft(
                    format = format,
                    rawValue = value,
                    label = label,
                    isPrimary = current.codes.none { it.rawValue.isNotBlank() }
                )
            )
        }
        checkDuplicate()
    }

    fun updateCode(id: String, format: String, value: String) = viewModelScope.launch {
        _state.update { current ->
            current.copy(codes = current.codes.map { if (it.id == id) it.copy(format = format, rawValue = value) else it })
        }
        checkDuplicate()
    }

    fun removeCode(id: String) = viewModelScope.launch {
        _state.update { current ->
            val remaining = current.codes.filterNot { it.id == id }
            val normalized = if (remaining.none { it.isPrimary } && remaining.isNotEmpty()) {
                remaining.mapIndexed { index, code -> code.copy(isPrimary = index == 0) }
            } else remaining
            current.copy(codes = normalized)
        }
        checkDuplicate()
    }

    fun setPrimary(id: String) = _state.update { current ->
        current.copy(codes = current.codes.map { it.copy(isPrimary = it.id == id) })
    }

    /** Выбрали своё фото как макет карты. */
    fun setCustomArt(uri: Uri) = _state.update {
        // Своё фото главнее фирменного макета.
        it.copy(newArtworkUri = uri, artworkAsset = null, clearArtwork = false)
    }

    fun setCustomArtBitmap(bitmap: android.graphics.Bitmap) = _state.update {
        it.copy(
            customArtBitmap = bitmap,
            newArtworkUri = null,
            artworkAsset = null,
            clearArtwork = false
        )
    }

    fun clearCustomArt() = _state.update {
        it.copy(
            newArtworkUri = null,
            customArtBitmap = null,
            customArt = null,
            clearArtwork = true
        )
    }

    fun setFrontImage(uri: Uri) = _state.update { it.copy(newFrontUri = uri, removeFront = false) }

    fun setBackImage(uri: Uri) = _state.update { it.copy(newBackUri = uri, removeBack = false) }

    fun clearFrontImage() = _state.update {
        // Чистим и путь к сохранённому файлу: иначе превью продолжает
        // показывать старое фото до перезахода на экран.
        it.copy(newFrontUri = null, frontPath = null, removeFront = true)
    }

    fun clearBackImage() = _state.update {
        it.copy(newBackUri = null, backPath = null, removeBack = true)
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    /** Сохраняет текущую позицию как точку этого магазина (однократный запрос GPS). */
    fun addCurrentLocation() = viewModelScope.launch {
        _state.update { it.copy(message = "Определяем местоположение…") }
        val point = container.locationHelper.currentLocation(7_000)
        if (point == null) {
            _state.update {
                it.copy(
                    message = "Не удалось определить позицию. Включите геолокацию и повторите."
                )
            }
            return@launch
        }
        savePoint(point)
    }

    fun removeLocation(locationId: String) = viewModelScope.launch {
        container.geoRepository.delete(locationId)
    }

    /** Убирает точку, добавленную до сохранения карты. */
    fun removePendingPoint(index: Int) = _state.update { state ->
        val points = state.pendingPoints.toMutableList()
        if (index in points.indices) points.removeAt(index)
        state.copy(pendingPoints = points.mapIndexed { i, saved ->
            saved.copy(label = labelFor(state, i, points.size))
        })
    }

    /** Сохраняет точку, выбранную вручную: ссылка, координаты или карта. */
    fun addPoint(point: GeoPoint) = viewModelScope.launch { savePoint(point) }

    private fun labelFor(state: EditState, index: Int, total: Int): String? {
        val name = state.storeName.ifBlank { "Магазин" }
        return if (total <= 1) name else "$name · ${index + 1}"
    }

    /**
     * Общая запись точки: до десяти на карту, с нумерацией, чтобы несколько
     * «Магнитов» отличались друг от друга. Для новой карты точки копятся в
     * состоянии и сохраняются вместе с картой.
     */
    private suspend fun savePoint(point: GeoPoint) {
        val current = _state.value
        if (current.cardId == null) {
            if (current.pendingPoints.size >= ru.bereza.megakart.data.GeoRepository.MAX_POINTS_PER_CARD) {
                _state.update { it.copy(message = "К карте можно привязать не более 10 точек") }
                return
            }
            val duplicate = current.pendingPoints.any {
                ru.bereza.megakart.data.GeoMath.distanceMeters(it.point, point) < 15.0
            }
            if (duplicate) {
                _state.update { it.copy(message = "Такая точка уже добавлена") }
                return
            }
            val points = current.pendingPoints + SavedPoint(
                id = java.util.UUID.randomUUID().toString(),
                cardId = "",
                point = point,
                radiusMeters = 45,
                label = null,
                createdAt = System.currentTimeMillis()
            )
            val labelled = points.mapIndexed { index, saved ->
                saved.copy(label = labelFor(current, index, points.size))
            }
            _state.update {
                it.copy(
                    pendingPoints = labelled,
                    message = "Точка добавлена. Сохраните карту — точка запишется вместе с ней."
                )
            }
            return
        }
        val cardId = current.cardId
        val existing = container.geoRepository.forCard(cardId)
        if (existing.size >= ru.bereza.megakart.data.GeoRepository.MAX_POINTS_PER_CARD) {
            _state.update { it.copy(message = "К карте можно привязать не более 10 точек") }
            return
        }
        val duplicate = existing.firstOrNull { saved ->
            ru.bereza.megakart.data.GeoMath.distanceMeters(saved.point, point) < 15.0
        }
        if (duplicate != null) {
            _state.update { it.copy(message = "Такая точка уже есть у этой карты") }
            return
        }
        val name = current.storeName.ifBlank { "Магазин" }
        val label = if (existing.isEmpty()) name else "$name · ${existing.size + 1}"
        val saved = container.geoRepository.add(
            cardId = cardId,
            point = point,
            label = label,
            radiusMeters = 45
        )
        _state.update {
            if (saved != null) {
                it.copy(
                    message = if (existing.isEmpty()) "Точка магазина сохранена"
                    else "Точка сохранена, всего ${existing.size + 1}"
                )
            } else {
                it.copy(message = "Не удалось сохранить точку")
            }
        }
    }

    fun showMessage(text: String) = _state.update { it.copy(message = text) }

    fun notifyGeoPermissionDenied() = _state.update {
        it.copy(message = "Без разрешения на геолокацию точку сохранить нельзя")
    }

    private suspend fun checkDuplicate() {
        val current = _state.value
        val code = current.codes.firstOrNull { it.rawValue.isNotBlank() } ?: run {
            _state.update { it.copy(duplicateStore = null) }
            return
        }
        val duplicate = container.cardRepository.findDuplicateStoreName(
            value = code.rawValue,
            format = code.format,
            excludeCardId = current.cardId
        )
        _state.update { it.copy(duplicateStore = duplicate) }
    }

    fun save(onSaved: (String) -> Unit) {
        val current = _state.value
        if (!current.canSave) {
            _state.update { it.copy(message = "Укажите название магазина или карты") }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            runCatching {
                // Макет не навязываем: подставляем из магазина только для новой
                // карты, пока пользователь сам ничего не выбрал и не удалил.
                val isNew = current.cardId == null
                val artwork = if (isNew && !current.clearArtwork) {
                    current.artworkAsset
                        ?: container.cardArtRepository.defaultFor(
                            current.storeId,
                            current.storeName
                        )
                } else {
                    current.artworkAsset
                }
                container.cardRepository.save(
                    CardDraft(
                        id = current.cardId,
                        storeId = current.storeId,
                        storeName = current.storeName.trim(),
                        title = current.title.trim(),
                        categoryId = current.categoryId,
                        paletteId = current.paletteId,
                        artworkAsset = artwork,
                        notes = current.notes,
                        favorite = current.favorite,
                        giftCard = current.giftCard,
                        balance = current.balance.takeIf { it.isNotBlank() },
                        currency = current.currency.takeIf { it.isNotBlank() },
                        expiresAt = current.expiresAt,
                        codes = current.codes.filter { it.rawValue.isNotBlank() },
                        newFrontUri = current.newFrontUri,
                        newArtworkUri = current.newArtworkUri,
                        newArtworkBitmap = current.customArtBitmap,
                        clearArtwork = current.clearArtwork,
                        newBackUri = current.newBackUri,
                        existingFrontPath = current.frontPath,
                        existingBackPath = current.backPath,
                        removeFront = current.removeFront,
                        removeBack = current.removeBack
                    ),
                    usageBumpStoreId = current.storeId
                )
            }.onSuccess { id ->
                // Точки, добавленные до сохранения, записываем вместе с картой.
                current.pendingPoints.forEach { pending ->
                    container.geoRepository.add(
                        cardId = id,
                        point = pending.point,
                        label = pending.label,
                        radiusMeters = pending.radiusMeters
                    )
                }
                _state.update { it.copy(saving = false, saved = true, pendingPoints = emptyList()) }
                onSaved(id)
            }.onFailure { error ->
                _state.update { it.copy(saving = false, message = error.message ?: "Не удалось сохранить карту") }
            }
        }
    }
}