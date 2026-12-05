package ru.bereza.megakart.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.bereza.megakart.AppContainer
import ru.bereza.megakart.data.db.CardWithDetails

class CardDetailViewModel(
    private val container: AppContainer,
    private val cardId: String
) : ViewModel() {

    val card: StateFlow<CardWithDetails?> = container.cardRepository.observeCard(cardId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { container.cardRepository.markUsed(cardId) }
    }

    fun toggleFavorite(current: Boolean) = viewModelScope.launch {
        container.cardRepository.toggleFavorite(cardId, !current)
    }

    fun setPrimaryBarcode(barcodeId: String) = viewModelScope.launch {
        container.cardRepository.setPrimaryBarcode(cardId, barcodeId)
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        container.cardRepository.delete(cardId)
        onDone()
    }
}
